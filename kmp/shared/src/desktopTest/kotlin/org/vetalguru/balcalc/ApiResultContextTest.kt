package org.vetalguru.balcalc

import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.vetalguru.balcalc.core.Api
import org.vetalguru.balcalc.core.ApiException
import org.vetalguru.balcalc.core.Engine

/**
 * A call goes on in the Api's result context, answered or failed: a caller
 * without a dispatcher of its own (a UI test's composition) must not go on in
 * the IO thread, where a change of state races the drawing.
 */
class ApiResultContextTest {
    private val uiThread = Executors.newSingleThreadExecutor { Thread(it, "ui") }.asCoroutineDispatcher()

    /**
     * The UI thread takes a moment to get to the answer: quicker than the
     * caller's suspension, it would let the caller go on in the IO thread.
     */
    private val ui = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = uiThread.dispatch(
            context,
            Runnable {
                Thread.sleep(20)
                block.run()
            },
        )
    }
    private val engine = Engine { method, _ ->
        // A core that takes a moment, as a real one does: an answer quicker than
        // the caller's suspension would let it go on in its own thread.
        Thread.sleep(20)
        if (method == "fail") """{"ok":false,"error":"No such rifle."}""" else """{"ok":true,"result":{}}"""
    }

    /** Where a caller that never dispatches (as the test's composition does) goes on after the call. */
    private fun after(api: Api, method: String): String = runBlocking {
        withContext(Dispatchers.Unconfined) {
            try {
                api.call(method)
            } catch (e: ApiException) {
                assertEquals("No such rifle.", e.message)
            }
            Thread.currentThread().name.substringBefore(" @")
        }
    }

    @Test
    fun answerAndFailureComeBackInTheResultContext() = uiThread.use {
        val api = Api(engine, resultContext = ui)
        assertEquals("ui", after(api, "state"))
        assertEquals("ui", after(api, "fail"))
    }

    /** Without one (the app: its callers are on the UI dispatcher already) nothing changes. */
    @Test
    fun withoutOneTheCallerGoesOnWhereTheCoreAnswered() {
        val where = after(Api(engine), "state")
        assert(where.startsWith("DefaultDispatcher-worker")) { where }
        assertFailsWith<ApiException> { runBlocking { Api(engine).call("fail") } }
    }
}
