package com.naad.music.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.FakeServer
import com.naad.music.data.jiosaavn.fixture
import com.naad.music.data.jiosaavn.textResponse
import com.naad.music.model.Album
import com.naad.music.model.SearchType
import com.naad.music.model.TopResults
import com.naad.music.model.Track
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.Page
import com.naad.music.ui.common.PagedViewModel
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.feature.search.SearchHistory
import com.naad.music.ui.feature.search.SearchViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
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

    /** The [SearchViewModel]s of the running test: their calls run on real threads. */
    private val searchVms = mutableListOf<SearchViewModel>()

    /** Calls a test left running end first, or they would come back to a Main dispatcher that is gone. */
    @After
    fun tearDown() {
        runBlocking { searchVms.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        Dispatchers.resetMain()
    }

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

    // --- PagedViewModel ----------------------------------------------------------------

    private fun songs(ids: IntRange) = ids.map { Track("saavn:$it", "Song $it", "", null, null, 0, null) }

    private fun PagedViewModel<Track>.count() = (items as LoadState.Loaded).value.size

    @Test
    fun `a paged list loads page by page up to its total`() = runTest {
        val asked = mutableListOf<Int>()
        val vm = PagedViewModel { page ->
            asked += page
            SourceResult.Success(Page(songs((page - 1) * 2 until minOf(page * 2, 5)), total = 5))
        }
        assertEquals(2, vm.count())
        assertEquals(5, vm.total)

        vm.loadMore()
        assertTrue(vm.hasMore)
        vm.loadMore()
        assertEquals(5, vm.count())
        assertFalse(vm.hasMore)

        vm.loadMore() // nothing left: no call
        assertEquals(listOf(1, 2, 3), asked)
    }

    @Test
    fun `a paged list without a total ends when a page adds nothing new`() = runTest {
        val vm = PagedViewModel { SourceResult.Success(Page(songs(1..3))) }
        assertTrue(vm.hasMore)

        vm.loadMore()
        assertEquals(3, vm.count())
        assertFalse(vm.hasMore)
    }

    @Test
    fun `a failed page keeps the list and is asked for again, and a failed first page can be reloaded`() = runTest {
        var fail = true
        val asked = mutableListOf<Int>()
        val vm = PagedViewModel { page ->
            asked += page
            if (fail) SourceResult.Failure(SourceError.Network) else SourceResult.Success(Page(songs(page..page)))
        }
        assertEquals(LoadState.Failed(SourceError.Network), vm.items)

        fail = false
        vm.reload()
        fail = true
        vm.loadMore()
        assertTrue(vm.loadMoreFailed)
        assertEquals(1, vm.count())

        fail = false
        vm.loadMore()
        assertFalse(vm.loadMoreFailed)
        assertEquals(2, vm.count())
        assertEquals(listOf(1, 1, 2, 2), asked)
    }

    // --- SearchViewModel: suggestions ----------------------------------------------------

    /** Recent Searches in memory, newest first, as the library keeps them. */
    private class FakeHistory(initial: List<String> = emptyList()) : SearchHistory {
        val list = MutableStateFlow(initial)
        override val searches: Flow<List<String>> = list
        override suspend fun record(query: String) {
            list.value = listOf(query) + (list.value - query)
        }
        override suspend fun remove(query: String) {
            list.value = list.value - query
        }
        override suspend fun clear() {
            list.value = emptyList()
        }
    }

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
            assertNull(awaitItem())

            type(vm, "t", forMs = 100)
            type(vm, "tu", forMs = 100)
            type(vm, "tum")
            val top = awaitItem()

            assertEquals("Tum Hi Ho", top?.top?.let { (it as Track).title })
            assertEquals("tum", server.autocompleteCalls().single().url.queryParameter("query"))
        }
    }

    @Test
    fun `retyping a query uses the cached results and makes no second call`() = runTest {
        // Answers differently per query, so a call for "TUM" would be visible as "hit TUM".
        val server = FakeServer { request ->
            val q = request.url.queryParameter("query")
            textResponse(request, """{"songs":{"data":[{"id":"$q","title":"hit $q","type":"song"}]}}""")
        }
        val vm = searchVm(server).first
        fun TopResults?.title() = (this?.groups?.single()?.items?.single() as Track).title
        vm.suggestions.test {
            assertNull(awaitItem())
            type(vm, "tum")
            assertEquals("hit tum", awaitItem().title())

            type(vm, "tu")
            assertEquals("hit tu", awaitItem().title())
            type(vm, "TUM")
            assertEquals("hit tum", awaitItem().title())

            assertEquals(listOf("tum", "tu"), server.autocompleteCalls().map { it.url.queryParameter("query") })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `one character is too short for a suggestion call`() = runTest {
        val (vm, server) = searchVm()
        vm.suggestions.test {
            assertNull(awaitItem())
            type(vm, "t")
            expectNoEvents()
            assertTrue(server.autocompleteCalls().isEmpty())
        }
    }

    @Test
    fun `a failed suggestion call shows none instead of an error`() = runTest {
        val vm = searchVm(FakeServer { textResponse(it, "oops", code = 500) }).first
        vm.suggestions.test {
            assertNull(awaitItem())
            type(vm, "tum")
            expectNoEvents()
        }
    }

    // --- SearchViewModel ---------------------------------------------------------------

    private fun searchVm(server: FakeServer = FakeServer.fixtures(), history: FakeHistory = FakeHistory()) =
        SearchViewModel(server.jioSaavn(), history).also { searchVms += it } to server

    @Test
    fun `results show after a search and end on an edit and on clear`() = runTest {
        val (vm, _) = searchVm()
        vm.queryState.setTextAndPlaceCursorAtEnd("kesariya")
        Snapshot.sendApplyNotifications()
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
        assertNull(vm.filter)
    }

    @Test
    fun `search does nothing for a blank query`() = runTest {
        val history = FakeHistory()
        val (vm, server) = searchVm(history = history)

        vm.queryState.setTextAndPlaceCursorAtEnd("   ")
        vm.submit()

        assertNull(vm.topResults.value)
        assertNull(vm.results.value)
        assertEquals(0, server.requests.size)
        assertEquals(emptyList<String>(), history.list.value)
    }

    @Test
    fun `submit shows All, from the typed suggestions without another call`() = runTest {
        val (vm, server) = searchVm()
        vm.suggestions.test {
            assertNull(awaitItem())
            type(vm, "tum")
            val typed = awaitItem()

            vm.submit()
            assertNull(vm.filter)
            assertEquals(LoadState.Loaded(typed), vm.topResults.value)
            assertNull(vm.results.value)
            assertEquals(1, server.autocompleteCalls().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `submit with nothing cached loads All, and a failure can be retried`() = runTest {
        var ok = false
        val server = FakeServer { request ->
            if (ok) textResponse(request, fixture("autocomplete_get.json")) else textResponse(request, "oops", code = 500)
        }
        val vm = searchVm(server).first
        vm.queryState.setTextAndPlaceCursorAtEnd("tum")

        vm.topResults.test {
            assertNull(awaitItem())
            vm.submit()
            assertEquals(LoadState.Loading, awaitItem())
            assertTrue(awaitItem() is LoadState.Failed)
            ok = true
            vm.retry()
            assertEquals(LoadState.Loading, awaitItem())
            assertTrue((awaitItem() as LoadState.Loaded).value.groups.isNotEmpty())
        }
    }

    @Test
    fun `See all searches that type for the query`() = runTest {
        val (vm, server) = searchVm()
        vm.queryState.setTextAndPlaceCursorAtEnd("kesariya")

        vm.results.test {
            assertNull(awaitItem())
            vm.submit(SearchType.Albums)
            assertEquals(LoadState.Loading, awaitItem())
            val loaded = awaitItem() as LoadState.Loaded
            assertEquals(SearchType.Albums, loaded.value.type)
            assertTrue(loaded.value.items.all { it is Album })
        }
        assertEquals(SearchType.Albums, vm.filter)
        assertNull(vm.topResults.value)
        assertEquals("""{"type":"albums"}""", server.requests.last().url.queryParameter("params"))
    }

    @Test
    fun `the Songs chip searches songs and publishes Loading then the page`() = runTest {
        val (vm, server) = searchVm()

        vm.results.test {
            assertNull(awaitItem())
            vm.queryState.setTextAndPlaceCursorAtEnd("  kesariya ")
            vm.submit()
            vm.selectFilter(SearchType.Songs)
            assertEquals(LoadState.Loading, awaitItem())
            val loaded = awaitItem() as LoadState.Loaded
            assertEquals(SearchType.Songs, loaded.value.type)
            assertEquals(20, loaded.value.items.size)
            assertTrue(loaded.value.items.all { it is Track })
        }
        // Not simply the last request: the "All" call that the chip cancelled can still arrive after this one.
        val songSearch = server.requests.single { it.url.queryParameter("__call") == "search.getResults" }
        assertEquals("kesariya", songSearch.url.queryParameter("q"))
        assertEquals("kesariya", vm.submittedQuery)
    }

    @Test
    fun `changing the chip re-runs the submitted query, not the edited text`() = runTest {
        val (vm, server) = searchVm()
        vm.queryState.setTextAndPlaceCursorAtEnd("kesariya")
        vm.submit(SearchType.Songs)
        waitUntil { vm.results.value is LoadState.Loaded }

        vm.queryState.setTextAndPlaceCursorAtEnd("something else, typed but not submitted")
        vm.selectFilter(SearchType.Albums)
        waitUntil { vm.results.value is LoadState.Loaded }

        assertTrue((vm.results.value as LoadState.Loaded).value.items.all { it is Album })
        assertEquals("kesariya", server.requests.last().url.queryParameter("query"))
        assertEquals("""{"type":"albums"}""", server.requests.last().url.queryParameter("params"))

        // Back to All: the top results for the submitted query.
        vm.selectFilter(null)
        waitUntil { vm.topResults.value is LoadState.Loaded }
        assertNull(vm.results.value)
        assertEquals("kesariya", server.autocompleteCalls().last().url.queryParameter("query"))
    }

    @Test
    fun `changing the chip before any search makes no request`() = runTest {
        val (vm, server) = searchVm()

        vm.selectFilter(SearchType.Artists)

        assertEquals(SearchType.Artists, vm.filter)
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
        val vm = searchVm(server).first
        vm.queryState.setTextAndPlaceCursorAtEnd("x")

        vm.results.test {
            assertNull(awaitItem())
            vm.submit(SearchType.Songs)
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
        vm.submit(SearchType.Songs)

        vm.clear()

        assertEquals("", vm.queryState.text.toString())
        assertNull(vm.submittedQuery)
        assertNull(vm.results.value)
        assertNull(vm.topResults.value)
    }

    // --- SearchViewModel: Recent Searches ----------------------------------------------------

    @Test
    fun `a submitted search goes to the top of Recent Searches, cleaned up`() = runTest {
        val history = FakeHistory(listOf("saiyaara", "arijit singh"))
        val (vm, _) = searchVm(history = history)

        vm.queryState.setTextAndPlaceCursorAtEnd("  sidhu   moose wala ")
        vm.submit()
        assertEquals(listOf("sidhu moose wala", "saiyaara", "arijit singh"), history.list.value)

        // Again, in other letter case: one entry, as last typed.
        vm.queryState.setTextAndPlaceCursorAtEnd("Arijit Singh")
        vm.submit(SearchType.Songs)
        assertEquals(listOf("Arijit Singh", "sidhu moose wala", "saiyaara"), history.list.value)
    }

    @Test
    fun `opening a result records the search that found it, and switching chips records nothing`() = runTest {
        val history = FakeHistory()
        val (vm, _) = searchVm(history = history)

        // While typing: what is typed.
        vm.queryState.setTextAndPlaceCursorAtEnd("tum h")
        vm.recordOpened()
        assertEquals(listOf("tum h"), history.list.value)

        // On the results page: the submitted query, even if a chip changed since.
        vm.queryState.setTextAndPlaceCursorAtEnd("kesariya")
        vm.submit()
        history.list.value = emptyList()
        vm.selectFilter(SearchType.Albums)
        assertEquals(emptyList<String>(), history.list.value)
        vm.recordOpened()
        assertEquals(listOf("kesariya"), history.list.value)

        // Nothing typed: nothing to record.
        vm.clear()
        vm.recordOpened()
        assertEquals(listOf("kesariya"), history.list.value)
    }

    @Test
    fun `a recent search runs again, and recent searches can be removed or cleared`() = runTest {
        val history = FakeHistory(listOf("saiyaara", "arijit singh"))
        val (vm, server) = searchVm(history = history)

        vm.searchAgain("arijit singh")
        assertEquals("arijit singh", vm.queryState.text.toString())
        assertEquals("arijit singh", vm.submittedQuery)
        assertTrue(vm.showingResults)
        assertEquals(listOf("arijit singh", "saiyaara"), history.list.value)
        waitUntil { vm.topResults.value is LoadState.Loaded }
        assertEquals("arijit singh", server.autocompleteCalls().last().url.queryParameter("query"))

        vm.removeRecent("saiyaara")
        assertEquals(listOf("arijit singh"), vm.recentSearches.value)
        vm.clearRecent()
        assertEquals(emptyList<String>(), vm.recentSearches.value)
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
        submit(SearchType.Songs)
        waitUntil { results.value is LoadState.Loaded }
    }

    private suspend fun SearchViewModel.loadMoreAndWait() {
        loadMore()
        waitUntil { !loadingMore }
    }

    @Test
    fun `more results load a page at a time and stop at the total`() = runTest {
        val server = pagedSearch(total = 45)
        val vm = searchVm(server).first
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
        val vm = searchVm(pagedSearch(total = 100, failPage = 2)).first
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
        val vm = searchVm(server).first
        vm.queryState.setTextAndPlaceCursorAtEnd("q")
        vm.searchAndWait()
        vm.loadMoreAndWait()
        vm.selectFilter(SearchType.Albums)
        waitUntil { vm.results.value is LoadState.Loaded }
        vm.selectFilter(SearchType.Songs)
        waitUntil { vm.results.value is LoadState.Loaded }

        assertEquals(20, vm.loadedCount())
        assertEquals("1", server.requests.last().url.queryParameter("p"))
    }
}
