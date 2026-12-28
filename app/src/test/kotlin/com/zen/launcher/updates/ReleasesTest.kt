package com.zen.launcher.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Robolectric supplies the real org.json, which is only a stub in plain unit tests.
@RunWith(RobolectricTestRunner::class)
class ReleasesTest {

    private fun release(
        tag: String,
        prerelease: Boolean = false,
        draft: Boolean = false,
        asset: String = "zen.apk",
        body: String = "\"Notes\""
    ) = """{"tag_name":"$tag","prerelease":$prerelease,"draft":$draft,"body":$body,
        "assets":[{"name":"$asset.sha256.txt","browser_download_url":"https://x/$tag/sum","size":1},
        {"name":"$asset","browser_download_url":"https://x/$tag/$asset","size":42,"digest":"sha256:ab12"}]}"""

    @Test
    fun `newer base version wins over a later timestamp`() {
        assertTrue(compareVersions("1.10.0-202601010000", "1.9.0-202612312359") > 0)
    }

    @Test
    fun `later timestamp wins within one base version`() {
        assertTrue(compareVersions("1.1.0-202612281200", "1.1.0-dev.202612281130") > 0)
        assertTrue(compareVersions("1.1.0-dev.202612281300", "1.1.0-202612281200") > 0)
        assertTrue(compareVersions("1.1.0-202612281200", "1.1.0") > 0)
        assertEquals(0, compareVersions("v1.1.0-202612281200", "1.1.0-202612281200"))
    }

    @Test
    fun `releases are newer than the first builds, which had no timestamp`() {
        assertTrue(compareVersions("0.2.0-202612281200", "0.2.0") > 0)
    }

    @Test
    fun `picks the highest stable version whatever the order`() {
        val json = "[${release("v1.1.0-202612010000")},${release("v1.2.0-202612020000")},${release("v1.1.1-202612030000")}]"
        val found = newestRelease(json, includeTestBuilds = false)!!
        assertEquals("1.2.0-202612020000", found.version)
        assertEquals("https://x/v1.2.0-202612020000/zen.apk", found.apkUrl)
        assertEquals("ab12", found.sha256)
        assertEquals(42L, found.sizeBytes)
        assertEquals("Notes", found.notes)
    }

    @Test
    fun `test builds only count when asked for, drafts never do`() {
        val json = "[${release("v1.3.0", draft = true)},${release("v1.2.0-dev.1", prerelease = true)},${release("v1.1.0")}]"
        assertEquals("1.1.0", newestRelease(json, includeTestBuilds = false)!!.version)
        assertEquals("1.2.0-dev.1", newestRelease(json, includeTestBuilds = true)!!.version)
    }

    @Test
    fun `releases without an APK are skipped and empty notes stay empty`() {
        val json = "[${release("v2.0.0", asset = "source.zip")},${release("v1.1.0", body = "null")}]"
        val found = newestRelease(json, includeTestBuilds = false)!!
        assertEquals("1.1.0", found.version)
        assertEquals("", found.notes)
        assertNull(newestRelease("[]", includeTestBuilds = false))
    }

    @Test
    fun `reads versions from the public feed`() {
        val feed = """<feed><id>tag:github.com,2008:https://github.com/a/b/releases</id>
            <entry><id>tag:github.com,2008:Repository/1/v1.1.0-dev.202612290000</id></entry>
            <entry><id>tag:github.com,2008:Repository/1/v1.1.0-202612280000</id></entry></feed>"""
        assertEquals("1.1.0-202612280000", newestFeedVersion(feed, includeTestBuilds = false))
        assertEquals("1.1.0-dev.202612290000", newestFeedVersion(feed, includeTestBuilds = true))
    }
}
