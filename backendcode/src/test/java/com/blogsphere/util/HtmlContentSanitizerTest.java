package com.blogsphere.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlContentSanitizerTest {

    @Test
    void preservesUploadedWebpImageElements() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<p>Before<img src=\"/uploads/abc_123-image.webp\" alt=\"Map\"></p>");

        assertTrue(sanitized.contains("<img src=\"/uploads/abc_123-image.webp\" alt=\"Map\">"));
    }

    @Test
    void preservesAbsoluteUploadedWebpImageUrlsReturnedByMediaApi() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<img src=\"http://localhost:8080/uploads/abc_123-image.webp\" alt=\"Map\">");

        assertTrue(sanitized.contains("<img src=\"http://localhost:8080/uploads/abc_123-image.webp\" alt=\"Map\">"));
    }

    @Test
    void removesUnsafeImageUrls() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<img src=\"javascript:alert(1)\" alt=\"bad\">");

        assertTrue(!sanitized.contains("javascript:"));
    }

    @Test
    void preservesUploadedVideoAndPlaybackControls() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<p>Before</p><video class=\"blog-video\" src=\"/uploads/clip-123.mp4\" controls playsinline preload=\"metadata\"></video><p>After</p>");

        assertTrue(sanitized.contains("<video"));
        assertTrue(sanitized.contains("src=\"/uploads/clip-123.mp4\""));
        assertTrue(sanitized.contains("controls"));
        assertTrue(sanitized.contains("playsinline"));
        assertTrue(sanitized.contains("<p>Before</p>"));
        assertTrue(sanitized.contains("<p>After</p>"));
    }

    @Test
    void stripsAbsoluteHttpUploadVideoSourceSoEditorMustNormalizeBeforePublish() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<video src=\"http://localhost:8080/uploads/abc-123.mp4\" controls></video>");

        assertTrue(!sanitized.contains("src=\"http://localhost:8080/uploads/abc-123.mp4\""));
    }

    @Test
    void preservesDirectHttpsMp4AndWebmUrls() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<video src=\"https://cdn.example.test/media/clip.mp4?token=abc\" controls></video>"
                        + "<video src=\"https://cdn.example.test/media/clip.webm\" controls></video>");

        assertTrue(sanitized.contains("src=\"https://cdn.example.test/media/clip.mp4?token=abc\""));
        assertTrue(sanitized.contains("src=\"https://cdn.example.test/media/clip.webm\""));
    }

    @Test
    void preservesOnlyTrustedYoutubeEmbedIframes() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<iframe src=\"https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ\" title=\"YouTube video\" "
                        + "class=\"blog-video-embed\" allow=\"accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share\" "
                        + "allowfullscreen referrerpolicy=\"strict-origin-when-cross-origin\"></iframe>");

        assertTrue(sanitized.contains("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ"));
        assertTrue(sanitized.contains("allowfullscreen"));
    }

    @Test
    void removesUntrustedIframeSourcesAndInsecureExternalVideoUrls() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<iframe src=\"https://evil.example.test/embed/dQw4w9WgXcQ\"></iframe>"
                        + "<video src=\"http://cdn.example.test/clip.mp4\" controls></video>");

        assertTrue(!sanitized.contains("evil.example.test"));
        assertTrue(!sanitized.contains("http://cdn.example.test"));
    }

    @Test
    void removesUnsafeVideoUrlsAndEmbeddedScripts() {
        String sanitized = HtmlContentSanitizer.sanitize(
                "<video src=\"javascript:alert(1)\" controls onerror=\"alert(1)\"></video><script>alert(1)</script><iframe src=\"https://example.com\"></iframe>");

        assertTrue(!sanitized.contains("javascript:"));
        assertTrue(!sanitized.contains("onerror"));
        assertTrue(!sanitized.contains("<script"));
        assertTrue(!sanitized.contains("src=\"https://example.com\""));
    }
}
