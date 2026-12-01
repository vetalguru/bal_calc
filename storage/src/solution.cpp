#include <ballistics/effects.h>
#include <ballistics/storage/repository.h>
#include <ballistics/storage/solution.h>

#include <algorithm>
#include <cctype>
#include <cmath>
#include <exception>
#include <string>
#include <utility>

namespace ballistics::storage {

namespace {

using sqlite_manager::Error;
using sqlite_manager::ErrorCode;

Error DataError(std::string message) { return {ErrorCode::kError, 0, std::move(message)}; }

template <typename T>
Result<T> Require(Database& db, Id id, const char* what) {
    auto r = Repository<T>(db).Get(id);
    if (!r) {
        return r.error();
    }
    auto& found = r.value();
    if (!found) {
        return DataError(std::string(what) + " " + std::to_string(id) + " not found");
    }
    return std::move(*found);
}

std::optional<DragTableId> TableByName(const std::string& name) {
    for (auto id :
         {DragTableId::kG1, DragTableId::kG2, DragTableId::kG5, DragTableId::kG6, DragTableId::kG7,
          DragTableId::kG8, DragTableId::kGI, DragTableId::kGS, DragTableId::kRA4}) {
        if (name == DragTableName(id)) {
            return id;
        }
    }
    return std::nullopt;
}

}  // namespace

Result<LoadedProfile> LoadProfile(Database& db, Id profile_id) {
    LoadedProfile p;
    {
        auto r = Require<ProfileRecord>(db, profile_id, "profile");
        if (!r) {
            return r.error();
        }
        p.profile = std::move(r).value();
    }
    {
        auto r = Require<RifleRecord>(db, p.profile.rifle_id, "rifle");
        if (!r) {
            return r.error();
        }
        p.rifle = std::move(r).value();
    }
    if (p.rifle.scope_id) {
        auto r = Require<ScopeRecord>(db, *p.rifle.scope_id, "scope");
        if (!r) {
            return r.error();
        }
        p.scope = std::move(r).value();
        // What a click really turns, as checked: every click count the
        // solution gives is in these (the forms keep the nominal values).
        p.scope->click_vertical_rad *= p.scope->elevation_click_scale;
        p.scope->click_horizontal_rad *= p.scope->windage_click_scale;
    }
    {
        auto r = Require<CartridgeRecord>(db, p.profile.cartridge_id, "cartridge");
        if (!r) {
            return r.error();
        }
        p.cartridge = std::move(r).value();
    }
    {
        auto r = Require<BulletRecord>(db, p.cartridge.bullet_id, "bullet");
        if (!r) {
            return r.error();
        }
        p.bullet = std::move(r).value();
    }
    if (p.bullet.curve_id) {
        auto r = Require<DragCurveRecord>(db, *p.bullet.curve_id, "drag curve");
        if (!r) {
            return r.error();
        }
        p.curve = std::move(r).value();
    }
    return p;
}

Result<DragModel> MakeDragModel(const BulletRecord& b, const DragCurveRecord* curve) {
    try {
        if (b.drag_kind == kDragKindCurve) {
            if (curve == nullptr) {
                return DataError("bullet '" + b.name + "' has no drag curve");
            }
            return DragModel::FromCurve(curve->points, b.mass_kg, b.diameter_m, b.form_factor);
        }
        const auto table = TableByName(b.drag_table);
        if (!table) {
            return DataError("bullet '" + b.name + "': unknown drag table " + b.drag_table);
        }
        if (b.drag_kind == kDragKindMultiBc) {
            return DragModel::FromMultiBc(*table, b.bc_bands);
        }
        if (!b.bc) {
            return DataError("bullet '" + b.name + "' has no BC");
        }
        return DragModel::FromBc(*table, *b.bc);
    } catch (const std::exception& e) {
        return DataError("bullet '" + b.name + "': " + e.what());
    }
}

double MuzzleVelocity(const CartridgeRecord& c, double powder_temp_k, double velocity_scale) {
    PowderSensitivity powder;
    powder.reference_velocity_mps = c.muzzle_velocity_mps;
    powder.reference_temperature_k = c.reference_powder_temp_k;
    powder.fraction_per_kelvin = c.powder_sensitivity_per_k;
    powder.table = c.velocity_points;
    return MuzzleVelocityAt(powder, powder_temp_k) * velocity_scale;
}

namespace {

// Magnums lose more velocity per inch (more powder for the bore).
bool IsMagnum(std::string caliber) {
    std::transform(caliber.begin(), caliber.end(), caliber.begin(),
                   [](unsigned char ch) { return static_cast<char>(std::tolower(ch)); });
    for (const char* word : {"mag", "prc", "wsm", "rum", "wby", "weatherby", "lapua", " wm"}) {
        if (caliber.find(word) != std::string::npos) {
            return true;
        }
    }
    return false;
}

}  // namespace

double BarrelFactor(const RifleRecord& rifle, const CartridgeRecord& cartridge) {
    if (!cartridge.velocity_points.empty()) {
        return 1.0;
    }
    const std::string& caliber = cartridge.caliber.empty() ? rifle.caliber : cartridge.caliber;
    return BarrelVelocityFactor(
        cartridge.barrel_length_m, rifle.barrel_length_m,
        IsMagnum(caliber) ? kBarrelExponentMagnum : kBarrelExponentStandard);
}

Result<Solution> Solve(const LoadedProfile& p, const ConditionsRecord& conditions,
                       double max_range_m, const SolverOptions& options) {
    auto drag = MakeDragModel(p.bullet, p.curve ? &*p.curve : nullptr);
    if (!drag) {
        return drag.error();
    }

    Shot base;
    try {
        // The profile's truing; an impossible one (a scale of 0) is bad data.
        base.drag = drag.value().Scaled(p.profile.drag_scale).WithMachScale(p.profile.dsf);
    } catch (const std::exception& e) {
        return DataError(std::string("profile truing: ") + e.what());
    }
    base.mass_kg = p.bullet.mass_kg;
    base.bullet_diameter_m = p.bullet.diameter_m;
    base.bullet_length_m = p.bullet.length_m;
    base.twist_m = p.rifle.twist_m;
    base.sight_height_m = p.rifle.sight_height_m;

    // Zero: the rifle's zero conditions, level, still air; the cartridge may
    // hit off the rifle's zero by the profile's offsets.
    Shot zero_shot = base;
    zero_shot.atmosphere = p.rifle.zero_atmosphere;
    // The box velocity in this rifle's barrel, times the truing scale.
    const double velocity_scale = p.profile.velocity_scale * BarrelFactor(p.rifle, p.cartridge);
    zero_shot.muzzle_velocity_mps =
        MuzzleVelocity(p.cartridge, p.rifle.zero_powder_temp_k, velocity_scale);
    if (conditions.latitude_rad) {
        zero_shot.gravity_mps2 =
            LocalGravity(*conditions.latitude_rad, zero_shot.atmosphere.altitude_m);
    }
    const ZeroResult zero = FindZero(zero_shot, p.rifle.zero_range_m, p.profile.zero_offset_up_m,
                                     options, p.profile.zero_offset_right_m);
    if (!zero.converged) {
        return DataError("could not zero at " + std::to_string(p.rifle.zero_range_m) + " m");
    }

    Shot shot = base;
    shot.atmosphere = conditions.atmosphere;
    shot.muzzle_velocity_mps = MuzzleVelocity(
        p.cartridge, conditions.powder_temp_k.value_or(conditions.atmosphere.temperature_k),
        velocity_scale);
    shot.look_angle_rad = conditions.look_angle_rad;
    shot.cant_rad = conditions.cant_rad;
    shot.winds = conditions.winds;
    shot.latitude_rad = conditions.latitude_rad;
    shot.azimuth_rad = conditions.azimuth_rad;
    if (conditions.latitude_rad) {
        shot.gravity_mps2 = LocalGravity(*conditions.latitude_rad, shot.atmosphere.altitude_m);
    }
    // A muzzle device (a suppressor too) on now but not at the zero (or the
    // other way round) throws the shot off where the zero put it.
    const PoiShift device = MuzzleDeviceShift(p.rifle);
    shot.elevation_rad = zero.elevation_rad + device.up_rad;
    shot.windage_rad = zero.windage_rad + device.right_rad;

    Trajectory traj = Fly(shot, max_range_m, options);
    return Solution{std::move(shot), zero, std::move(traj)};
}

PoiShift MuzzleDeviceShift(const RifleRecord& rifle) {
    PoiShift out;
    const bool stated = !rifle.muzzle_device.empty() && rifle.muzzle_device != "none";
    if (stated && rifle.muzzle_device_on != rifle.zeroed_with_device) {
        // Off now but on at the zero: back by the shift.
        const double sign = rifle.muzzle_device_on ? 1.0 : -1.0;
        out.up_rad = sign * rifle.muzzle_poi_up_rad;
        out.right_rad = sign * rifle.muzzle_poi_right_rad;
    }
    return out;
}

double ToClicks(double angle_rad, double click_rad, bool round) {
    if (!(click_rad > 0.0)) {
        return 0.0;
    }
    const double clicks = angle_rad / click_rad;
    return round ? std::round(clicks) : clicks;
}

}  // namespace ballistics::storage
