// Schema migrations: a database of every older version reaches the latest with
// its data; a failed migration leaves the file as it was; released migrations
// stay as they shipped. v3: a v2 database (every profile owning its rifle,
// scope and cartridge) becomes independent rifles and cartridges plus their
// pairs; v4: a profile keeps its drag scale factor (DSF) table.
#include <ballistics/storage/database.h>
#include <ballistics/storage/repository.h>
#include <ballistics/storage/solution.h>
#include <gtest/gtest.h>
#include <sqlite_manager/connection.h>
#include <sqlite_manager/statement.h>

#include <array>
#include <cstdint>
#include <filesystem>
#include <string>
#include <string_view>

#include "../storage/src/schema.h"

namespace ballistics::storage {
namespace {

// A database file in the temp folder, gone again with the object.
class TempFile {
   public:
    explicit TempFile(const std::string& name)
        : path_(std::filesystem::temp_directory_path() / ("balcalc_migration_" + name + ".db")) {
        std::filesystem::remove(path_);
    }
    ~TempFile() {
        std::error_code ec;
        std::filesystem::remove(path_, ec);
    }
    TempFile(const TempFile&) = delete;
    TempFile& operator=(const TempFile&) = delete;
    TempFile(TempFile&&) = delete;
    TempFile& operator=(TempFile&&) = delete;
    [[nodiscard]] std::string path() const { return path_.string(); }

   private:
    std::filesystem::path path_;
};

// What an older app left behind: the migrations up to `version` run as that
// app ran them, with `data` added at version `data_at`, before the later ones.
void MakeDatabase(const std::string& path, std::int64_t version, std::int64_t data_at,
                  const char* data) {
    sqlite_manager::Connection c;
    ASSERT_TRUE(c.Open(path).ok());
    for (const detail::Migration& m : detail::Migrations()) {
        if (m.version > version) {
            break;
        }
        ASSERT_TRUE(c.Execute(m.sql).ok()) << "v" << m.version;
        if (m.version == data_at) {
            ASSERT_TRUE(c.Execute(data).ok()) << "data at v" << m.version;
        }
    }
    ASSERT_TRUE(c.Execute("PRAGMA user_version = " + std::to_string(version)).ok());
    ASSERT_TRUE(c.Close().ok());
}

std::int64_t Count(sqlite_manager::Connection& c, const std::string& sql) {
    auto stmt = sqlite_manager::Statement::Prepare(c, sql);
    if (!stmt || !stmt.value().Step()) {
        ADD_FAILURE() << "cannot run: " << sql;
        return -1;
    }
    return stmt.value().ColumnInt64(0);
}

// FNV-1a: a fingerprint of a migration's SQL, the same on every platform.
std::uint64_t Fingerprint(std::string_view text) {
    std::uint64_t hash = 14695981039346656037ULL;
    for (const char ch : text) {
        hash ^= static_cast<unsigned char>(ch);
        hash *= 1099511628211ULL;
    }
    return hash;
}

// A v1 database as the first versions wrote it: one profile per rifle,
// scope and cartridge, a shot log, conditions with wind.
constexpr const char* kVersionOneData = R"sql(
INSERT INTO bullet (id, name, caliber, diameter_m, mass_kg, drag_kind, drag_table, bc, source)
    VALUES (1, 'SMK 175', '.308', 0.00782, 0.01134, 'bc', 'G7', 0.243, 'user');
INSERT INTO bullet_bc_band (bullet_id, velocity_mps, bc) VALUES (1, 600, 0.240), (1, 800, 0.245);
INSERT INTO cartridge (id, name, bullet_id, muzzle_velocity_mps, powder_sensitivity_per_k)
    VALUES (1, 'Tikka load', 1, 790, 0.0012);
INSERT INTO cartridge_velocity_point (cartridge_id, powder_temp_k, velocity_mps)
    VALUES (1, 263.15, 770), (1, 303.15, 800);
INSERT INTO rifle (id, name, caliber, twist_m, sight_height_m)
    VALUES (1, 'Tikka', '.308 Win', 0.254, 0.045);
INSERT INTO reticle (id, name, units) VALUES (1, 'Mil-dot', 'mrad');
INSERT INTO scope (id, name, click_units, click_vertical_rad, click_horizontal_rad, reticle_id)
    VALUES (1, 'Scope', 'moa', 0.0000727, 0.0000727, 1);
INSERT INTO profile (id, name, rifle_id, scope_id, cartridge_id, zero_range_m, zero_offset_up_m,
                     zero_altitude_m, zero_pressure_pa, zero_temperature_k, zero_humidity,
                     zero_powder_temp_k, velocity_scale, drag_scale)
    VALUES (1, 'Tikka', 1, 1, 1, 200, 0.01, 350, 97000, 268.15, 0.4, 270.15, 1.01, 0.98);
INSERT INTO dope_log (profile_id, range_m, observed_elevation_rad, altitude_m, pressure_pa,
                      temperature_k, humidity)
    VALUES (1, 600, 0.004, 0, 101325, 288.15, 0.5), (1, 800, 0.0065, 0, 101325, 288.15, 0.5);
INSERT INTO conditions (id, name, temperature_k) VALUES (1, 'Range', 278.15);
INSERT INTO wind_zone (conditions_id, seq, until_range_m, speed_mps, from_rad)
    VALUES (1, 0, 500, 3, 1.57), (1, 1, 1000, 5, 1.57);
INSERT INTO app_setting (key, value) VALUES ('units', 'mrad');
)sql";

TEST(StorageMigration, EveryOlderVersionReachesTheLatestWithItsData) {
    for (std::int64_t from = 1; from <= Database::LatestSchemaVersion(); ++from) {
        SCOPED_TRACE("from v" + std::to_string(from));
        const TempFile file("from_v" + std::to_string(from));
        MakeDatabase(file.path(), from, 1, kVersionOneData);

        Database db;
        ASSERT_TRUE(db.Open(file.path()).ok());
        EXPECT_EQ(db.SchemaVersion().value(), Database::LatestSchemaVersion());
        auto& c = db.connection();
        EXPECT_EQ(Count(c, "SELECT count(*) FROM pragma_foreign_key_check"), 0);
        EXPECT_EQ(
            Count(c, "SELECT count(*) FROM pragma_integrity_check WHERE integrity_check <> 'ok'"),
            0);

        // Nothing lost on the way.
        EXPECT_EQ(Count(c, "SELECT count(*) FROM bullet_bc_band WHERE bullet_id = 1"), 2);
        EXPECT_EQ(Count(c, "SELECT count(*) FROM cartridge_velocity_point WHERE cartridge_id = 1"),
                  2);
        EXPECT_EQ(Count(c, "SELECT count(*) FROM dope_log WHERE profile_id = 1"), 2);
        EXPECT_EQ(Count(c, "SELECT count(*) FROM wind_zone WHERE conditions_id = 1"), 2);
        EXPECT_EQ(Count(c, "SELECT count(*) FROM app_setting WHERE value = 'mrad'"), 1);

        const LoadedProfile tikka = LoadProfile(db, 1).value();
        EXPECT_EQ(tikka.rifle.name, "Tikka");
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_range_m, 200.0);  // v3: from the profile
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_atmosphere.pressure_pa, 97000.0);
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_powder_temp_k, 270.15);
        ASSERT_TRUE(tikka.scope.has_value());
        EXPECT_EQ(tikka.scope->click_units, "moa");
        EXPECT_EQ(tikka.scope->focal_plane, "ffp");  // v2: the default
        EXPECT_EQ(tikka.cartridge.caliber, ".308 Win");
        EXPECT_DOUBLE_EQ(tikka.profile.zero_offset_up_m, 0.01);
        EXPECT_DOUBLE_EQ(tikka.profile.velocity_scale, 1.01);
        EXPECT_TRUE(tikka.profile.dsf.empty());

        ConditionsRecord air;
        air.atmosphere = tikka.rifle.zero_atmosphere;
        auto sol = Solve(tikka, air, 1000.0);
        ASSERT_TRUE(sol.ok()) << sol.error().message;
    }
}

TEST(StorageMigration, ProfilesSharingARifleGiveItTheFirstOnesZero) {
    const TempFile file("shared_rifle");
    MakeDatabase(file.path(), 2, 2, R"sql(
INSERT INTO bullet (id, name, diameter_m, mass_kg, drag_kind, drag_table, bc)
    VALUES (1, 'A', 0.00782, 0.01134, 'bc', 'G7', 0.243), (2, 'B', 0.00782, 0.0108, 'bc', 'G7', 0.22);
INSERT INTO cartridge (id, name, bullet_id, muzzle_velocity_mps) VALUES (1, 'A', 1, 790), (2, 'B', 2, 820);
INSERT INTO rifle (id, name, caliber) VALUES (1, 'Shared', '.308 Win');
INSERT INTO profile (id, name, rifle_id, cartridge_id, zero_range_m) VALUES (2, 'Second', 1, 2, 300),
                                                                           (1, 'First', 1, 1, 200);
)sql");
    Database db;
    ASSERT_TRUE(db.Open(file.path()).ok());
    EXPECT_DOUBLE_EQ(LoadProfile(db, 1).value().rifle.zero_range_m, 200.0);
    EXPECT_DOUBLE_EQ(LoadProfile(db, 2).value().rifle.zero_range_m, 200.0);  // the same rifle
    EXPECT_EQ(LoadProfile(db, 2).value().cartridge.caliber, ".308 Win");
}

TEST(StorageMigration, ASuppressorBecomesTheMuzzleDevice) {
    // v6 kept a suppressor as its own part, over a muzzle device: at v7 it is
    // the device, with its name and shift; a rifle without one keeps its own.
    const TempFile file("suppressor");
    MakeDatabase(file.path(), 6, 6, R"sql(
INSERT INTO rifle (id, name, muzzle_device, muzzle_poi_up_rad, has_suppressor, suppressor_name,
                   suppressor_poi_up_rad, suppressor_poi_right_rad, suppressor_poi_units,
                   suppressor_on, zeroed_with_suppressor)
    VALUES (1, 'Quiet', 'brake', 0.0001, 1, 'Ase Utra SL7', -0.0004, 0.0002, 'mrad', 0, 1);
INSERT INTO rifle (id, name, muzzle_device, muzzle_poi_up_rad, zeroed_with_device)
    VALUES (2, 'Loud', 'brake', 0.0003, 1);
)sql");
    Database db;
    ASSERT_TRUE(db.Open(file.path()).ok());
    const RifleRecord quiet = *Repository<RifleRecord>(db).Get(1).value();
    EXPECT_EQ(quiet.muzzle_device, "suppressor");
    EXPECT_EQ(quiet.muzzle_device_name, "Ase Utra SL7");
    EXPECT_DOUBLE_EQ(quiet.muzzle_poi_up_rad, -0.0004);
    EXPECT_DOUBLE_EQ(quiet.muzzle_poi_right_rad, 0.0002);
    EXPECT_EQ(quiet.muzzle_poi_units, "mrad");
    EXPECT_FALSE(quiet.muzzle_device_on);
    EXPECT_TRUE(quiet.zeroed_with_device);
    const RifleRecord loud = *Repository<RifleRecord>(db).Get(2).value();
    EXPECT_EQ(loud.muzzle_device, "brake");
    EXPECT_TRUE(loud.muzzle_device_name.empty());
    EXPECT_DOUBLE_EQ(loud.muzzle_poi_up_rad, 0.0003);
    EXPECT_TRUE(loud.zeroed_with_device);
}

TEST(StorageMigration, AFailedMigrationLeavesTheDatabaseAsItWas) {
    // Two v2 profiles of the same rifle and cartridge break v3's one pair per
    // rifle and cartridge: Open fails, and the file stays a whole v2 database.
    const TempFile file("failed");
    MakeDatabase(file.path(), 2, 2, R"sql(
INSERT INTO bullet (id, name, diameter_m, mass_kg, drag_kind, drag_table, bc)
    VALUES (1, 'A', 0.00782, 0.01134, 'bc', 'G7', 0.243);
INSERT INTO cartridge (id, name, bullet_id, muzzle_velocity_mps) VALUES (1, 'A', 1, 790);
INSERT INTO rifle (id, name) VALUES (1, 'R');
INSERT INTO profile (id, name, rifle_id, cartridge_id, zero_range_m) VALUES (1, 'One', 1, 1, 100),
                                                                           (2, 'Two', 1, 1, 300);
)sql");
    {
        Database db;
        EXPECT_FALSE(db.Open(file.path()).ok());
    }
    sqlite_manager::Connection c;
    ASSERT_TRUE(c.Open(file.path()).ok());
    EXPECT_EQ(Count(c, "PRAGMA user_version"), 2);
    EXPECT_EQ(Count(c, "SELECT count(*) FROM profile WHERE zero_range_m IN (100, 300)"), 2);
    EXPECT_EQ(
        Count(c, "SELECT count(*) FROM pragma_table_info('rifle') WHERE name = 'zero_range_m'"), 0);
    ASSERT_TRUE(c.Close().ok());
}

TEST(StorageMigration, ReleasedMigrationsStayAsTheyShipped) {
    // Databases in users' hands went through these: a changed one would leave
    // theirs different from a new one. Add a migration with its fingerprint;
    // never change one.
    const std::array shipped{
        0xa1f5854d88777368ULL,  // v1
        0x3e9917d11105c129ULL,  // v2
        0x85d61d5c59bda9cbULL,  // v3
        0x7f5222bc3d12a1aaULL,  // v4
        0xfe6b003e39b6464dULL,  // v5
        0x74f24d6da514d810ULL,  // v6
        0x968854099501e6adULL,  // v7
        0x9d7dcd938a92c1adULL,  // v8
    };
    const auto& migrations = detail::Migrations();
    ASSERT_EQ(migrations.size(), std::size(shipped))
        << "a new migration needs its fingerprint here";
    for (std::size_t i = 0; i < migrations.size(); ++i) {
        EXPECT_EQ(migrations[i].version, static_cast<std::int64_t>(i + 1))
            << "versions go 1, 2, 3...";
        EXPECT_EQ(Fingerprint(migrations[i].sql), shipped[i])
            << "v" << migrations[i].version << " changed; its fingerprint is 0x" << std::hex
            << Fingerprint(migrations[i].sql);
    }
}

TEST(StorageMigration, VersionTwoProfilesBecomeRiflesCartridgesAndPairs) {
    const auto path = (std::filesystem::temp_directory_path() / "balcalc_v2.db").string();
    std::filesystem::remove(path);
    {
        sqlite_manager::Connection c;
        ASSERT_TRUE(c.Open(path).ok());
        for (const detail::Migration& m : detail::Migrations()) {
            if (m.version <= 2) {
                ASSERT_TRUE(c.Execute(m.sql).ok()) << "v" << m.version;
            }
        }
        ASSERT_TRUE(c.Execute(R"sql(
PRAGMA user_version = 2;
INSERT INTO bullet (id, name, caliber, diameter_m, mass_kg, drag_kind, drag_table, bc, source)
    VALUES (1, 'SMK 175', '.308', 0.00782, 0.01134, 'bc', 'G7', 0.243, 'user'),
           (2, 'ELD-M 140', '6.5mm', 0.00671, 0.00907, 'bc', 'G7', 0.326, 'user');
INSERT INTO cartridge (id, name, bullet_id, muzzle_velocity_mps)
    VALUES (1, 'Tikka', 1, 790), (2, 'Bergara', 2, 830);
INSERT INTO rifle (id, name, caliber, twist_m, sight_height_m)
    VALUES (1, 'Tikka', '.308 Win', 0.254, 0.045), (2, 'Bergara', '', 0.203, 0.05);
INSERT INTO scope (id, name, click_units, click_vertical_rad, click_horizontal_rad)
    VALUES (1, 'Tikka', 'moa', 0.0000727, 0.0000727), (2, 'Bergara', 'mrad', 0.0001, 0.0001);
INSERT INTO profile (id, name, rifle_id, scope_id, cartridge_id, zero_range_m,
                     zero_offset_up_m, zero_altitude_m, zero_pressure_pa, zero_temperature_k,
                     zero_humidity, zero_powder_temp_k, velocity_scale, drag_scale)
    VALUES (1, 'Tikka', 1, 1, 1, 200, 0.01, 350, 97000, 268.15, 0.4, 270.15, 1.01, 0.98),
           (2, 'Bergara', 2, 2, 2, 100, 0, 0, 101325, 288.15, 0.5, 288.15, 1, 1);
INSERT INTO dope_log (profile_id, range_m, observed_elevation_rad, altitude_m, pressure_pa,
                      temperature_k, humidity)
    VALUES (1, 600, 0.004, 0, 101325, 288.15, 0.5), (1, 800, 0.0065, 0, 101325, 288.15, 0.5);
)sql")
                        .ok());
        ASSERT_TRUE(c.Close().ok());
    }
    {
        Database db;
        ASSERT_TRUE(db.Open(path).ok());
        EXPECT_EQ(db.SchemaVersion().value(), Database::LatestSchemaVersion());

        const LoadedProfile tikka = LoadProfile(db, 1).value();
        EXPECT_EQ(tikka.rifle.name, "Tikka");
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_range_m, 200.0);
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_atmosphere.altitude_m, 350.0);
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_atmosphere.pressure_pa, 97000.0);
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_atmosphere.temperature_k, 268.15);
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_atmosphere.humidity, 0.4);
        EXPECT_DOUBLE_EQ(tikka.rifle.zero_powder_temp_k, 270.15);
        ASSERT_TRUE(tikka.scope.has_value());
        EXPECT_EQ(tikka.scope->click_units, "moa");
        // What depends on the pair stays with it.
        EXPECT_DOUBLE_EQ(tikka.profile.zero_offset_up_m, 0.01);
        EXPECT_DOUBLE_EQ(tikka.profile.velocity_scale, 1.01);
        EXPECT_DOUBLE_EQ(tikka.profile.drag_scale, 0.98);
        EXPECT_TRUE(tikka.profile.dsf.empty());  // v4: no DSF yet
        // Calibre: the rifle's, or the bullet's when the rifle has none.
        EXPECT_EQ(tikka.cartridge.caliber, ".308 Win");
        const LoadedProfile bergara = LoadProfile(db, 2).value();
        EXPECT_EQ(bergara.cartridge.caliber, "6.5mm");
        EXPECT_EQ(bergara.scope->click_units, "mrad");

        // The shot log survived (no cascade from the column changes).
        auto count = sqlite_manager::Statement::Prepare(
            db.connection(), "SELECT count(*) FROM dope_log WHERE profile_id = 1");
        ASSERT_TRUE(count.ok());
        ASSERT_TRUE(count.value().Step().ok());
        EXPECT_EQ(count.value().ColumnInt64(0), 2);

        ConditionsRecord air;
        air.atmosphere = tikka.rifle.zero_atmosphere;
        auto sol = Solve(tikka, air, 1000.0);
        ASSERT_TRUE(sol.ok()) << sol.error().message;
    }
    std::error_code ec;
    std::filesystem::remove(path, ec);
    EXPECT_FALSE(ec) << ec.message();
}

TEST(StorageMigration, ProfileKeepsItsDsfTable) {
    Database db;
    ASSERT_TRUE(db.Open(":memory:").ok());
    BulletRecord b;
    b.name = "SMK";
    b.diameter_m = 0.00782;
    b.mass_kg = 0.01134;
    b.bc = 0.243;
    const Id bullet = Repository<BulletRecord>(db).Save(b).value();
    CartridgeRecord c;
    c.name = "Load";
    c.bullet_id = bullet;
    c.muzzle_velocity_mps = 790;
    const Id cartridge = Repository<CartridgeRecord>(db).Save(c).value();
    RifleRecord r;
    r.name = "Rifle";
    r.sight_height_m = 0.05;
    const Id rifle = Repository<RifleRecord>(db).Save(r).value();
    ProfileRecord p;
    p.name = "Pair";
    p.rifle_id = rifle;
    p.cartridge_id = cartridge;
    p.dsf = {{1.2, 1.0}, {0.9, 1.08}, {1.05, 1.03}};
    const Id id = Repository<ProfileRecord>(db).Save(p).value();

    const ProfileRecord back = Repository<ProfileRecord>(db).Get(id).value().value();
    ASSERT_EQ(back.dsf.size(), 3u);
    EXPECT_DOUBLE_EQ(back.dsf[0].mach, 0.9);  // sorted by Mach
    EXPECT_DOUBLE_EQ(back.dsf[0].factor, 1.08);
    EXPECT_DOUBLE_EQ(back.dsf[2].mach, 1.2);

    // More drag in the transonic part: more elevation at 1200 m, none at 300 m.
    ConditionsRecord air;
    const LoadedProfile with = LoadProfile(db, id).value();
    LoadedProfile without = with;
    without.profile.dsf.clear();
    const auto at = [&](const LoadedProfile& lp, double m) {
        return Solve(lp, air, m + 1).value().trajectory.AtSlantRange(m)->hold_elevation_rad;
    };
    EXPECT_NEAR(at(with, 300.0), at(without, 300.0), 1e-12);
    EXPECT_GT(at(with, 1200.0), at(without, 1200.0) + 3e-5);  // ~0.05 mrad, Mach 0.85 there

    // Saving the profile again rewrites the table; deleting it removes it.
    ProfileRecord edit = back;
    edit.dsf = {{1.0, 1.1}};
    ASSERT_TRUE(Repository<ProfileRecord>(db).Save(edit).ok());
    EXPECT_EQ(Repository<ProfileRecord>(db).Get(id).value()->dsf.size(), 1u);
    ASSERT_TRUE(Repository<ProfileRecord>(db).Remove(id).ok());
    auto count =
        sqlite_manager::Statement::Prepare(db.connection(), "SELECT count(*) FROM profile_dsf");
    ASSERT_TRUE(count.ok());
    ASSERT_TRUE(count.value().Step().ok());
    EXPECT_EQ(count.value().ColumnInt64(0), 0);
}

}  // namespace
}  // namespace ballistics::storage
