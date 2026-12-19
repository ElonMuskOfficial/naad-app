package com.naad.music.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import app.cash.turbine.test
import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.FakeServer
import com.naad.music.data.jiosaavn.textResponse
import com.naad.music.model.Album
import com.naad.music.model.SearchType
import com.naad.music.model.Suggestion
import com.naad.music.model.Track
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.feature.search.SearchViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- ResourceViewModel -------------------------------------------------------------

    @Test
    fun `resource loads on creation and reload goes through Loading again`() = runTest {
        var calls = 0
        val vm = ResourceViewModel { SourceResult.Success(++calls) }

        vm.state.test {
            assertEquals(LoadState.Loaded(1), awaitItem())
            vm.reload()
            assertEquals(LoadState.Loaded(2), expectMostRecentItem())
        }
    }

    @Test
    fun `resource shows Loading until the call finishes`() = runTest {
        val gate = CompletableDeferred<SourceResult<String>>()
        val vm = ResourceViewModel { gate.await() }

        vm.state.test {
            assertEquals(LoadState.Loading, awaitItem())
            gate.complete(SourceResult.Success("done"))
            assertEquals(LoadState.Loaded("done"), awaitItem())
        }
    }

    @Test
    fun `resource failure can be retried`() = runTest {
        var fail = true
        val vm = ResourceViewModel<String> {
            if (fail) SourceResult.Failure(SourceError.Network) else SourceResult.Success("ok")
        }

        vm.state.test {
            assertEquals(LoadState.Failed(SourceError.Network), awaitItem())
            fail = false
            vm.reload()
            assertEquals(LoadState.Loaded("ok"), expectMostRecentItem())
        }
    }

    @Test
    fun `refresh keeps the content on screen while it loads again`() = runTest {
        val gate = CompletableDeferred<SourceResult<Int>>()
        var calls = 0
        val vm = ResourceViewModel { if (++calls == 1) SourceResult.Success(1) else gate.await() }

        vm.refresh()
        assertEquals(LoadState.Loaded(1), vm.state.value)
        assertTrue(vm.isRefreshing.value)

        gate.complete(SourceResult.Success(2))
        assertEquals(LoadState.Loaded(2), vm.state.value)
        assertFalse(vm.isRefreshing.value)
    }

    @Test
    fun `a failed refresh keeps the content and reports why`() = runTest {
        var fail = false
        val vm = ResourceViewModel<String> {
            if (fail) SourceResult.Failure(SourceError.Network) else SourceResult.Success("old")
        }

        vm.refreshFailures.test {
            fail = true
            vm.refresh()
            assertEquals(SourceError.Network, awaitItem())
            assertEquals(LoadState.Loaded("old"), vm.state.value)
            assertFalse(vm.isRefreshing.value)
        }
    }

    @Test
    fun `refresh from an error screen reloads like Retry`() = runTest {
        var fail = true
        val vm = ResourceViewModel<String> {
            if (fail) SourceResult.Failure(SourceError.Network) else SourceResult.Success("ok")
        }
        assertEquals(LoadState.Failed(SourceError.Network), vm.state.value)

        fail = false
        vm.refresh()
        assertEquals(LoadState.Loaded("ok"), vm.state.value)
    }

    @Test
    fun `a refresh while one is running is ignored`() = runTest {
        val gate = CompletableDeferred<SourceResult<Int>>()
        var calls = 0
        val vm = ResourceViewModel { if (++calls == 1) SourceResult.Success(1) else gate.await() }

        vm.refresh()
        vm.refresh()
        assertEquals(2, calls)

        gate.complete(SourceResult.Success(2))
        assertEquals(LoadState.Loaded(2), vm.state.value)
    }

    // --- SearchViewModel: suggestions ----------------------------------------------------

    private fun FakeServer.autocompleteCalls() = requests.filter { it.url.queryParameter("__call") == "autocomplete.get" }

    /** Types [text] into the bar and lets the debounce run out; compose would do the apply notification. */
    private fun TestScope.type(vm: SearchViewModel, text: String, forMs: Long = SearchViewModel.SUGGESTION_DEBOUNCE_MS + 1) {
        vm.queryState.setTextAndPlaceCursorAtEnd(text)
        Snapshot.sendApplyNotifications()
        advanceTimeBy(forMs)
    }

    @Test
    fun `suggestions come once typing pauses, not per keystroke`() = runTest {
        val (vm, server) = searchVm()
        vm.suggestions.test {
            assertEquals(emptyList<Suggestion>(), awaitItem())

            type(vm, "t", forMs = 100)
            type(vm, "tu", forMs = 100)
            type(vm, "tum")
            val suggestions = awaitItem()

            assertTrue(suggestions.isNotEmpty())
            assertEquals("tum", server.autocompleteCalls().single().url.queryParameter("query"))
        }
    }

    @Test
    fun `retyping a query uses the cached suggestions and makes no second call`() = runTest {
        // Answers differently per query, so a call for "TUM" would be visible as "hit TUM".
        val server = FakeServer { request ->
            textResponse(request, """{"songs":{"data":[{"title":"hit ${request.url.queryParameter("query")}"}]}}""")
        }
        val vm = SearchViewModel(server.jioSaavn())
        vm.suggestions.test {
            assertEquals(emptyList<Suggestion>(), awaitItem())
            type(vm, "tum")
            assertEquals("hit tum", awaitItem().single().title)

            type(vm, "tu")
            assertEquals("hit tu", awaitItem().single().title)
            type(vm, "TUM")
            assertEquals("hit tum", awaitItem().single().title)

            assertEquals(listOf("tum", "tu"), server.autocompleteCalls().map { it.url.queryParameter("query") })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `results show after a search and end on back, on an edit and on clear`() = runTest {
        val (vm, _) = searchVm()
        vm.queryState.setTextAndPlaceCursorAtEnd("kesariya")
        Snapshot.sendApplyNotifications()
        assertFalse(vm.showingResults)

        vm.submit()
        assertTrue(vm.showingResults)

        vm.backToSuggestions()
        assertFalse(vm.showingResults)

        vm.submit()
        assertTrue(vm.showingResults)
        vm.queryState.setTextAndPlaceCursorAtEnd("kesariya x")
        Snapshot.sendApplyNotifications()
        assertFalse(vm.showingResults)

        vm.queryState.setTextAndPlaceCursorAtEnd("kesariya")
        Snapshot.sendApplyNotifications()
        assertTrue(vm.showingResults)
        vm.clear()
        assertFalse(vm.showingResults)
    }

    @Test
    fun `going back from results brings the suggestions for the same text back without another call`() = runTest {
        val (vm, server) = searchVm()
        vm.suggestions.test {
            assertEquals(emptyList<Suggestion>(), awaitItem())
            type(vm, "tum")
            val typed = awaitItem()
            assertTrue(typed.isNotEmpty())

            vm.submit()
            Snapshot.sendApplyNotifications()
            advanceTimeBy(SearchViewModel.SUGGESTION_DEBOUNCE_MS + 1)
            assertEquals(emptyList<Suggestion>(), awaitItem())

            vm.backToSuggestions()
            Snapshot.sendApplyNotifications()
            advanceTimeBy(SearchViewModel.SUGGESTION_DEBOUNCE_MS + 1)
            assertEquals(typed, awaitItem())
            assertEquals(1, server.autocompleteCalls().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `back from a chosen suggestion's results puts back what was typed`() = runTest {
        val (vm, _) = searchVm()
        vm.queryState.setTextAndPlaceCursorAtEnd("tum")
        vm.chooseSuggestion(Suggestion("Tum Hi Ho", SearchType.Songs, null))
        assertEquals("Tum Hi Ho", vm.queryState.text.toString())

        vm.backToSuggestions()
        assertEquals("tum", vm.queryState.text.toString())

        // A query searched from the keyboard is what was typed, so going back keeps it.
        vm.queryState.setTextAndPlaceCursorAtEnd("sitaare")
        vm.submit()
        vm.backToSuggestions()
        assertEquals("sitaare", vm.queryState.text.toString())
    }

    @Test
    fun `one character is too short for a suggestion call`() = runTest {
        val (vm, server) = searchVm()
        vm.suggestions.test {
            assertEquals(emptyList<Suggestion>(), awaitItem())
            type(vm, "t")
            expectNoEvents()
            assertTrue(server.autocompleteCalls().isEmpty())
        }
    }

    @Test
    fun `choosing a suggestion searches its kind and asks for no more suggestions`() = runTest {
        val (vm, server) = searchVm()
        vm.suggestions.test {
            assertEquals(emptyList<Suggestion>(), awaitItem())
            type(vm, "tum")
            val album = awaitItem().first { it.type == SearchType.Albums }

            vm.chooseSuggestion(album)
            advanceTimeBy(SearchViewModel.SUGGESTION_DEBOUNCE_MS + 1)
            Snapshot.sendApplyNotifications()
            advanceTimeBy(SearchViewModel.SUGGESTION_DEBOUNCE_MS + 1)

            assertEquals(album.title, vm.queryState.text.toString())
            assertEquals(SearchType.Albums, vm.type)
            assertEquals(album.title, vm.submittedQuery)
            assertEquals(1, server.autocompleteCalls().size)
            assertEquals(
                """{"type":"albums"}""",
                server.requests.last { it.url.queryParameter("__call") == "search.getMoreResults" }.url.queryParameter("params"),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failed suggestion call shows none instead of an error`() = runTest {
        val vm = SearchViewModel(FakeServer { textResponse(it, "oops", code = 500) }.jioSaavn())
        vm.suggestions.test {
            assertEquals(emptyList<Suggestion>(), awaitItem())
            type(vm, "tum")
            expectNoEvents()
        }
    }

    // --- SearchViewModel ---------------------------------------------------------------

    private fun searchVm(server: FakeServer = FakeServer.fixtures()) = SearchViewModel(server.jioSaavn()) to server

    @Test
    fun `search does nothing for a blank query`() = runTest {
        val (vm, server) = searchVm()

        vm.queryState.setTextAndPlaceCursorAtEnd("   ")
        vm.submit()

        assertNull(vm.results.value)
        assertEquals(0, server.requests.size)
    }

    @Test
    fun `submit searches songs and publishes Loading then the page`() = runTest {
        val (vm, server) = searchVm()

        vm.results.test {
            assertNull(awaitItem())
            vm.queryState.setTextAndPlaceCursorAtEnd("  kesariya ")
            vm.submit()
            assertEquals(LoadState.Loading, awaitItem())
            val loaded = awaitItem() as LoadState.Loaded
            assertEquals(SearchType.Songs, loaded.value.type)
            assertEquals(20, loaded.value.items.size)
            assertTrue(loaded.value.items.all { it is Track })
        }
        assertEquals("kesariya", server.requests.single().url.queryParameter("q"))
        assertEquals("kesariya", vm.submittedQuery)
    }

    @Test
    fun `changing the type re-runs the submitted query, not the edited text`() = runTest {
        val (vm, server) = searchVm()

        vm.results.test {
            assertNull(awaitItem())
            vm.queryState.setTextAndPlaceCursorAtEnd("kesariya")
            vm.submit()
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(SearchType.Songs, (awaitItem() as LoadState.Loaded).value.type)

            vm.queryState.setTextAndPlaceCursorAtEnd("something else, typed but not submitted")
            vm.selectType(SearchType.Albums)
            assertEquals(LoadState.Loading, awaitItem())
            val loaded = awaitItem() as LoadState.Loaded
            assertEquals(SearchType.Albums, loaded.value.type)
            assertTrue(loaded.value.items.all { it is Album })
        }
        assertEquals("kesariya", server.requests.last().url.queryParameter("query"))
        assertEquals("""{"type":"albums"}""", server.requests.last().url.queryParameter("params"))
    }

    @Test
    fun `changing the type before any search makes no request`() = runTest {
        val (vm, server) = searchVm()

        vm.selectType(SearchType.Artists)

        assertEquals(SearchType.Artists, vm.type)
        assertNull(vm.results.value)
        assertEquals(0, server.requests.size)
    }

    @Test
    fun `a failed search is a Failed state and retry runs it again`() = runTest {
        var ok = false
        val server = FakeServer { request ->
            if (ok) textResponse(request, """{"total":"0","results":[]}""")
            else textResponse(request, """{"status":"failure","msg":"down"}""")
        }
        val vm = SearchViewModel(server.jioSaavn())
        vm.queryState.setTextAndPlaceCursorAtEnd("x")

        vm.results.test {
            assertNull(awaitItem())
            vm.submit()
            assertEquals(LoadState.Loading, awaitItem())
            assertTrue((awaitItem() as LoadState.Failed).error is SourceError.Api)
            ok = true
            vm.retry()
            assertEquals(LoadState.Loading, awaitItem())
            assertEquals(0, (awaitItem() as LoadState.Loaded).value.items.size)
        }
    }

    @Test
    fun `clear resets the query and results`() = runTest {
        val (vm, _) = searchVm()
        vm.queryState.setTextAndPlaceCursorAtEnd("kesariya")
        vm.submit()

        vm.clear()

        assertEquals("", vm.queryState.text.toString())
        assertNull(vm.submittedQuery)
        assertNull(vm.results.value)
    }

    // --- SearchViewModel: more pages -----------------------------------------------------

    /** A song search of [total] results, 20 a page; [failPage] answers with a server error. */
    private fun pagedSearch(total: Int, failPage: Int? = null) = com.naad.music.data.jiosaavn.FakeServer { request ->
        val page = request.url.queryParameter("p")!!.toInt()
        if (page == failPage) return@FakeServer com.naad.music.data.jiosaavn.textResponse(request, "oops", code = 500)
        val from = (page - 1) * 20
        val songs = (from until minOf(from + 20, total)).joinToString(",") { """{"id":"s$it","title":"Song $it","type":"song"}""" }
        com.naad.music.data.jiosaavn.textResponse(request, """{"total":"$total","start":"${from + 1}","results":[$songs]}""")
    }

    private fun SearchViewModel.loadedCount() = (results.value as LoadState.Loaded).value.items.size

    /** The fake server answers on OkHttp's threads, so wait (in real time, briefly) for the call to land. */
    private suspend fun waitUntil(condition: () -> Boolean) = kotlinx.coroutines.withContext(Dispatchers.Default) {
        kotlinx.coroutines.withTimeout(5_000) { while (!condition()) kotlinx.coroutines.delay(5) }
    }

    private suspend fun SearchViewModel.searchAndWait() {
        submit()
        waitUntil { results.value is LoadState.Loaded }
    }

    private suspend fun SearchViewModel.loadMoreAndWait() {
        loadMore()
        waitUntil { !loadingMore }
    }

    @Test
    fun `more results load a page at a time and stop at the total`() = runTest {
        val server = pagedSearch(total = 45)
        val vm = SearchViewModel(server.jioSaavn())
        vm.queryState.setTextAndPlaceCursorAtEnd("q")
        vm.searchAndWait()
        assertEquals(20, vm.loadedCount())
        assertTrue(vm.hasMore)

        vm.loadMoreAndWait()
        assertEquals(40, vm.loadedCount())
        vm.loadMoreAndWait()
        assertEquals(45, vm.loadedCount())
        assertFalse(vm.hasMore)

        vm.loadMore() // nothing left: no call
        assertEquals(listOf("1", "2", "3"), server.requests.map { it.url.queryParameter("p") })
    }

    @Test
    fun `a failed page keeps the results and can be tried again`() = runTest {
        val vm = SearchViewModel(pagedSearch(total = 100, failPage = 2).jioSaavn())
        vm.queryState.setTextAndPlaceCursorAtEnd("q")
        vm.searchAndWait()
        vm.loadMoreAndWait()

        assertEquals(20, vm.loadedCount())
        assertTrue(vm.loadMoreFailed)
        assertTrue(vm.hasMore)
    }

    @Test
    fun `a new search starts again from the first page`() = runTest {
        val server = pagedSearch(total = 100)
        val vm = SearchViewModel(server.jioSaavn())
        vm.queryState.setTextAndPlaceCursorAtEnd("q")
        vm.searchAndWait()
        vm.loadMoreAndWait()
        vm.selectType(com.naad.music.model.SearchType.Albums)
        waitUntil { vm.results.value is LoadState.Loaded }
        vm.selectType(com.naad.music.model.SearchType.Songs)
        waitUntil { vm.results.value is LoadState.Loaded }

        assertEquals(20, vm.loadedCount())
        assertEquals("1", server.requests.last().url.queryParameter("p"))
    }
}
