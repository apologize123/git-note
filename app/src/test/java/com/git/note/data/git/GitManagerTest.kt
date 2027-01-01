package com.git.note.data.git

import com.git.note.data.git.ConflictKind
import com.git.note.data.git.ConflictSide
import com.git.note.data.git.MergeOutcome
import com.git.note.data.git.PushOutcome
import java.io.File
import org.eclipse.jgit.api.Git
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Exercises [GitManager] against real temporary repositories and a local bare remote.
 *
 * Local transport is used on purpose: `file://`-style remotes run the same fetch/merge/push code
 * paths without a network or credentials, so these tests are deterministic on CI.
 */
class GitManagerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var remoteUrl: String

    @Before
    fun setUp() {
        val bare = File(folder.root, "remote.git")
        Git.init().setBare(true).setInitialBranch("main").setDirectory(bare).call().close()
        remoteUrl = bare.absolutePath
    }

    @Test
    fun `init commits changes and ignores a no-op commit`() {
        val (store, git) = newRepo("a")
        git.init("main")
        store.writeText("note.md", "hello\n")

        assertTrue(git.commitAll("first"))
        assertFalse(git.commitAll("nothing to commit"))
        assertEquals("main", git.currentBranch())
        assertEquals("main", git.status("main").branch)
    }

    @Test
    fun `hasLocalCommit is false on an unborn branch and true after the first commit`() {
        val (store, git) = newRepo("unborn")
        git.init("main")
        assertFalse(git.hasLocalCommit())

        store.writeText("note.md", "hello\n")
        git.commitAll("first")
        assertTrue(git.hasLocalCommit())
    }

    @Test
    fun `init moves an existing repo onto the configured branch`() {
        val (store, git) = newRepo("legacy-branch")
        git.init("master")
        store.writeText("note.md", "hello\n")
        assertTrue(git.commitAll("legacy"))

        // Simulates a repo previously synced on master while the config now targets main.
        git.init("main", authorName = "", email = "gitnote@local")

        val dir = File(folder.root, "legacy-branch")
        Git.open(dir).use { open ->
            assertEquals("refs/heads/main", open.repository.fullBranch)
            assertTrue(open.repository.resolve("refs/heads/main") != null)
        }
        assertEquals("main", git.currentBranch())
    }

    @Test
    fun `configureRemote keeps chunked http uploads for gzip-intolerant servers`() {
        val (_, git) = newRepo("http-compat")
        git.init("main")
        git.configureRemote(remoteUrl, "main")
        // Re-configuring must not drop the setting (the server rejects gzip request bodies).
        git.configureRemote(remoteUrl, "main")
        Git.open(File(folder.root, "http-compat")).use { open ->
            assertEquals(
                "1",
                open.repository.config.getString("http", null, "postBuffer"),
            )
        }
    }

    @Test
    fun `pushes to the remote and a clone sees the note`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "base\n")
        gitA.commitAll("base")
        assertEquals(PushOutcome.OK, gitA.push("main", null))

        val (storeB, _) = cloneRepo("b")
        assertEquals("base\n", storeB.readText("shared.md"))
    }

    @Test
    fun `push updates remote tracking status without waiting for another fetch`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "base\n")
        gitA.commitAll("base")
        gitA.push("main", null)

        // Simulate a subsequent sync after the remote branch already existed:
        // fetch updates the remote-tracking ref, a new local commit is made and pushed.
        gitA.fetch("main", null)
        storeA.writeText("shared.md", "second\n")
        gitA.commitAll("second")
        assertEquals(PushOutcome.OK, gitA.push("main", null))

        val status = gitA.status("main")
        assertFalse(status.dirty)
        assertEquals(0, status.ahead)
        assertEquals(0, status.behind)
    }

    @Test
    fun `diverged edits conflict and keeping ours resolves with the local version`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "base\n")
        gitA.commitAll("base")
        gitA.push("main", null)

        val (storeB, gitB) = cloneRepo("b")

        storeA.writeText("shared.md", "from a\n")
        gitA.commitAll("a edits")
        gitA.push("main", null)

        storeB.writeText("shared.md", "from b\n")
        gitB.commitAll("b edits")
        gitB.fetch("main", null)

        assertEquals(MergeOutcome.CONFLICT, gitB.merge("main"))
        val conflicts = gitB.listConflicts()
        assertEquals(listOf("shared.md"), conflicts.map { it.path })
        assertEquals(ConflictKind.TEXT, conflicts.single().kind)
        assertTrue(gitB.status("main").mergeInProgress)

        gitB.resolveWithSide("shared.md", ConflictSide.OURS)
        assertTrue(gitB.listConflicts().isEmpty())
        gitB.completeMerge("merge remote")

        assertEquals("from b\n", storeB.readText("shared.md"))
        assertEquals(PushOutcome.OK, gitB.push("main", null))
    }

    @Test
    fun `commitAll refuses to stage or commit unresolved conflicts`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "base\n")
        gitA.commitAll("base")
        gitA.push("main", null)
        val (storeB, gitB) = cloneRepo("b")

        storeA.writeText("shared.md", "from a\n")
        gitA.commitAll("a edits")
        gitA.push("main", null)

        storeB.writeText("shared.md", "from b\n")
        gitB.commitAll("b edits")
        gitB.fetch("main", null)
        assertEquals(MergeOutcome.CONFLICT, gitB.merge("main"))
        val conflicted = storeB.readText("shared.md")

        val result = runCatching { gitB.commitAll("sync while conflicted") }

        assertTrue("commitAll must not auto-stage unresolved files", result.isFailure)
        assertTrue(gitB.status("main").mergeInProgress)
        assertEquals(listOf("shared.md"), gitB.listConflicts().map { it.path })
        assertEquals(conflicted, storeB.readText("shared.md"))
        assertTrue(
            "merge must not run again while a merge is in progress",
            runCatching { gitB.merge("main") }.isFailure,
        )
    }

    @Test
    fun `keeping theirs resolves with the remote version`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "base\n")
        gitA.commitAll("base")
        gitA.push("main", null)
        val (storeB, gitB) = cloneRepo("b")

        storeA.writeText("shared.md", "from a\n")
        gitA.commitAll("a edits")
        gitA.push("main", null)

        storeB.writeText("shared.md", "from b\n")
        gitB.commitAll("b edits")
        gitB.fetch("main", null)
        assertEquals(MergeOutcome.CONFLICT, gitB.merge("main"))

        gitB.resolveWithSide("shared.md", ConflictSide.THEIRS)
        gitB.completeMerge("merge remote")

        assertEquals("from a\n", storeB.readText("shared.md"))
    }

    @Test
    fun `binary files conflict and keep the chosen side byte for byte`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeBytes("pic.png", byteArrayOf(0x01, 0x00, 0x02))
        gitA.commitAll("base image")
        gitA.push("main", null)
        val (storeB, gitB) = cloneRepo("b")

        storeA.writeBytes("pic.png", byteArrayOf(0x09, 0x00, 0x09))
        gitA.commitAll("a image")
        gitA.push("main", null)

        storeB.writeBytes("pic.png", byteArrayOf(0x07, 0x00, 0x07))
        gitB.commitAll("b image")
        gitB.fetch("main", null)
        assertEquals(MergeOutcome.CONFLICT, gitB.merge("main"))

        val conflict = gitB.listConflicts().single()
        assertEquals(ConflictKind.BINARY, conflict.kind)

        gitB.resolveWithSide("pic.png", ConflictSide.THEIRS)
        gitB.completeMerge("merge image")

        assertTrue(storeB.readBytes("pic.png", 1024)!!.contentEquals(byteArrayOf(0x09, 0x00, 0x09)))
    }

    @Test
    fun `aborting a merge restores the local file`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "base\n")
        gitA.commitAll("base")
        gitA.push("main", null)
        val (storeB, gitB) = cloneRepo("b")

        storeA.writeText("shared.md", "from a\n")
        gitA.commitAll("a edits")
        gitA.push("main", null)

        storeB.writeText("shared.md", "from b\n")
        gitB.commitAll("b edits")
        gitB.fetch("main", null)
        assertEquals(MergeOutcome.CONFLICT, gitB.merge("main"))

        gitB.abortMerge()
        assertEquals("from b\n", storeB.readText("shared.md"))
        assertFalse(gitB.status("main").mergeInProgress)
        assertTrue(gitB.listConflicts().isEmpty())
    }

    @Test
    fun `a plain push is rejected when the remote moved ahead`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("a.md", "a\n")
        gitA.commitAll("a")
        gitA.push("main", null)
        val (storeB, gitB) = cloneRepo("b")

        storeB.writeText("b.md", "b\n")
        gitB.commitAll("b")

        storeA.writeText("a.md", "a2\n")
        gitA.commitAll("a2")
        gitA.push("main", null)

        assertEquals(PushOutcome.REJECTED_NON_FAST_FORWARD, gitB.push("main", null))
    }

    @Test
    fun `unrelated histories are detected and the remote can be adopted`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "remote\n")
        gitA.commitAll("remote")
        gitA.push("main", null)

        val (storeB, gitB) = newRepo("b")
        gitB.init("main")
        gitB.configureRemote(remoteUrl, "main")
        storeB.writeText("local.md", "local\n")
        gitB.commitAll("local")

        gitB.fetch("main", null)
        assertEquals(MergeOutcome.UNRELATED_HISTORIES, gitB.merge("main"))
        assertTrue(gitB.unrelatedHistories("main"))

        gitB.adoptRemote("main", null)
        assertEquals("remote\n", storeB.readText("shared.md"))
        assertFalse(storeB.exists("local.md"))
        assertFalse(gitB.unrelatedHistories("main"))
    }

    @Test
    fun `non overlapping edits merge cleanly without a conflict`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "line1\nline2\nline3\n")
        gitA.commitAll("base")
        gitA.push("main", null)
        val (storeB, gitB) = cloneRepo("b")

        storeA.writeText("shared.md", "A\nline2\nline3\n")
        gitA.commitAll("a edits top")
        gitA.push("main", null)

        storeB.writeText("shared.md", "line1\nline2\nB\n")
        gitB.commitAll("b edits bottom")
        gitB.fetch("main", null)

        assertEquals(MergeOutcome.MERGED, gitB.merge("main"))
        assertTrue(gitB.listConflicts().isEmpty())
        assertEquals("A\nline2\nB\n", storeB.readText("shared.md"))
        assertEquals(PushOutcome.OK, gitB.push("main", null))
    }

    @Test
    fun `remote deletion against a local edit conflicts and keeping local keeps the file`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("note.md", "base\n")
        gitA.commitAll("base")
        gitA.push("main", null)
        val (storeB, gitB) = cloneRepo("b")

        storeA.delete("note.md")
        gitA.commitAll("delete note")
        gitA.push("main", null)

        storeB.writeText("note.md", "local edit\n")
        gitB.commitAll("edit note")
        gitB.fetch("main", null)
        assertEquals(MergeOutcome.CONFLICT, gitB.merge("main"))

        val conflict = gitB.listConflicts().single()
        assertEquals("note.md", conflict.path)
        assertEquals(ConflictKind.DELETED_REMOTE, conflict.kind)

        gitB.resolveWithSide("note.md", ConflictSide.OURS)
        gitB.completeMerge("keep local edit")
        assertEquals("local edit\n", storeB.readText("note.md"))
        assertEquals(PushOutcome.OK, gitB.push("main", null))
    }

    @Test
    fun `markResolved stages a conflict fixed by hand in the editor`() {
        val (storeA, gitA) = remoteRepo("a")
        storeA.writeText("shared.md", "base\n")
        gitA.commitAll("base")
        gitA.push("main", null)
        val (storeB, gitB) = cloneRepo("b")

        storeA.writeText("shared.md", "from a\n")
        gitA.commitAll("a edits")
        gitA.push("main", null)

        storeB.writeText("shared.md", "from b\n")
        gitB.commitAll("b edits")
        gitB.fetch("main", null)
        assertEquals(MergeOutcome.CONFLICT, gitB.merge("main"))

        storeB.writeText("shared.md", "resolved by hand\n")
        gitB.markResolved("shared.md")
        assertTrue(gitB.listConflicts().isEmpty())

        gitB.completeMerge("hand resolved")
        assertEquals("resolved by hand\n", storeB.readText("shared.md"))
        assertEquals(PushOutcome.OK, gitB.push("main", null))
    }

    /**
     * Opt-in live HTTP tests: set MYNOTE_GIT_REMOTE_URL plus either user/password or a token to
     * exercise real auth against a server (e.g. `http://localhost:8080/admin/note.git`).
     * Each test force-pushes a fixed throwaway branch; lightweight servers such as `gitf`
     * do not support remote branch deletion, so the tests do not try to clean it up.
     */
    @Test
    fun `pushes and pulls against a live remote with basic auth`() {
        val url = System.getenv("MYNOTE_GIT_REMOTE_URL")
        val user = System.getenv("MYNOTE_GIT_USER")
        val password = System.getenv("MYNOTE_GIT_PASSWORD")
        Assume.assumeTrue(
            "set MYNOTE_GIT_REMOTE_URL, MYNOTE_GIT_USER and MYNOTE_GIT_PASSWORD to run",
            !url.isNullOrBlank() && !user.isNullOrBlank() && !password.isNullOrBlank(),
        )
        exerciseLiveRemote(url!!, "mynote-it-basic", "$user:$password")
    }

    @Test
    fun `pushes and pulls against a live remote with token auth`() {
        val url = System.getenv("MYNOTE_GIT_REMOTE_URL")
        val token = System.getenv("MYNOTE_GIT_TOKEN")
        Assume.assumeTrue(
            "set MYNOTE_GIT_REMOTE_URL and MYNOTE_GIT_TOKEN to run",
            !url.isNullOrBlank() && !token.isNullOrBlank(),
        )
        exerciseLiveRemote(url!!, "mynote-it-token", token!!)
    }

    private fun exerciseLiveRemote(url: String, branch: String, secret: String) {
        val dir = File(folder.root, "live-$branch-a").also { it.mkdirs() }
        val store = TestStore(dir)
        val git = GitManager(dir)
        git.init(branch)
        git.configureRemote(url, branch)
        val noteText = "hello ${System.currentTimeMillis()}\n"
        store.writeText("it.md", noteText)
        assertTrue(git.commitAll("integration commit"))
        assertEquals(PushOutcome.OK, git.push(branch, secret, force = true))

        val localHead = Git.open(dir).use { it.repository.resolve("refs/heads/$branch")?.name }
        val remote = git.remoteHeads(url, secret)
        assertEquals(localHead, remote["refs/heads/$branch"]?.name)

        // A fresh repository fetches the same branch back through the same auth path.
        val pullDir = File(folder.root, "live-$branch-b").also { it.mkdirs() }
        val pullStore = TestStore(pullDir)
        val pullGit = GitManager(pullDir)
        pullGit.init(branch)
        pullGit.configureRemote(url, branch)
        pullGit.adoptRemote(branch, secret)
        assertEquals(noteText, pullStore.readText("it.md"))
    }

    private fun newRepo(name: String): Pair<TestStore, GitManager> {
        val dir = File(folder.root, name)
        dir.mkdirs()
        val store = TestStore(dir)
        return store to GitManager(dir)
    }

    private fun remoteRepo(name: String): Pair<TestStore, GitManager> {
        val (store, git) = newRepo(name)
        git.init("main")
        git.configureRemote(remoteUrl, "main")
        return store to git
    }

    private fun cloneRepo(name: String): Pair<TestStore, GitManager> {
        val dir = File(folder.root, name)
        // Turn off autocrlf before the checkout: the host's system gitconfig may enable it on
        // Windows, which would rewrite LF note content to CRLF and make assertions host-dependent.
        Git.cloneRepository()
            .setURI(remoteUrl)
            .setDirectory(dir)
            .setNoCheckout(true)
            .call()
            .close()
        Git.open(dir).use { git ->
            git.repository.config.setBoolean("core", null, "autocrlf", false)
            git.repository.config.save()
            git.checkout().setName("main").call()
        }
        val store = TestStore(dir)
        return store to GitManager(dir)
    }

/** Minimal file access helper mirroring the methods the git tests need from a notes store. */
private class TestStore(private val root: File) {
    private fun file(path: String) = File(root, path)

    fun writeText(path: String, text: String) {
        file(path).apply { parentFile?.mkdirs() }.writeText(text)
    }

    fun readText(path: String): String = file(path).readText()

    fun writeBytes(path: String, bytes: ByteArray) {
        file(path).apply { parentFile?.mkdirs() }.writeBytes(bytes)
    }

    fun readBytes(path: String, maxBytes: Int? = null): ByteArray {
        val bytes = file(path).readBytes()
        return if (maxBytes != null && bytes.size > maxBytes) bytes.copyOf(maxBytes) else bytes
    }

    fun exists(path: String): Boolean = file(path).exists()

    fun delete(path: String) {
        file(path).delete()
    }
}
}

