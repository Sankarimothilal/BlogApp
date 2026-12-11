package com.blogsphere.util;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** Sanitizes rich blog content before it is stored or returned to a renderer. */
public final class HtmlContentSanitizer {

    private static final Safelist BLOG_CONTENT = new Safelist() {
        @Override
        public boolean isSafeAttribute(String tagName, Element element, Attribute attribute) {
            String value = attribute.getValue();
            if ("img".equals(tagName) && "src".equals(attribute.getKey())
                    && value.matches("/uploads/[A-Za-z0-9_-]+\\.(?:jpg|jpeg|png|webp)")) {
                return true;
            }
            if ("video".equals(tagName) && "src".equals(attribute.getKey())) {
                return isUploadedVideoPath(value) || isHttpsDirectVideoUrl(value);
            }
            if ("iframe".equals(tagName)) {
                return switch (attribute.getKey()) {
                    case "src" -> isTrustedYoutubeEmbed(value);
                    case "allow" -> "accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share".equals(value);
                    case "allowfullscreen" -> value.isEmpty();
                    case "referrerpolicy" -> "strict-origin-when-cross-origin".equals(value);
                    case "class" -> "blog-video-embed".equals(value);
                    default -> super.isSafeAttribute(tagName, element, attribute);
                };
            }
            if ("a".equals(tagName) && "href".equals(attribute.getKey())
                    && value.matches("^(?:/(?!/)|\\.{1,2}/|#|\\?)[^\\\\]*$")) {
                return true;
            }
            return super.isSafeAttribute(tagName, element, attribute);
        }
    }
            .addTags("a", "b", "blockquote", "br", "code", "div", "em", "h1", "h2", "h3",
                    "h4", "h5", "h6", "hr", "i", "iframe", "img", "li", "ol", "p", "pre", "s", "video",
                    "span", "strong", "sub", "sup", "u", "ul")
            .addAttributes("a", "href", "title")
            .addAttributes("img", "src", "alt", "title", "width", "height")
            .addAttributes("video", "src", "controls", "playsinline", "preload", "class")
            .addAttributes("iframe", "src", "title", "allow", "allowfullscreen", "referrerpolicy", "class")
            .addProtocols("a", "href", "http", "https", "mailto")
            .addProtocols("img", "src", "http", "https")
            .addProtocols("video", "src", "https")
            .addProtocols("iframe", "src", "https")
            .preserveRelativeLinks(true);

    private HtmlContentSanitizer() {}

    public static String sanitize(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return Jsoup.clean(html, "", BLOG_CONTENT);
    }

    private static boolean isUploadedVideoPath(String value) {
        return value.matches("/uploads/[A-Za-z0-9_-]+\\.(?:mp4|webm)");
    }

    private static boolean isHttpsDirectVideoUrl(String value) {
        try {
            URI uri = new URI(value);
            String path = uri.getPath();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getHost() != null
                    && uri.getUserInfo() == null
                    && path != null
                    && path.matches("(?i).+\\.(?:mp4|webm)");
        } catch (URISyntaxException ex) {
            return false;
        }
    }

    private static boolean isTrustedYoutubeEmbed(String value) {
        try {
            URI uri = new URI(value);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            boolean trustedHost = host.equals("youtube.com") || host.equals("www.youtube.com")
                    || host.equals("youtube-nocookie.com") || host.equals("www.youtube-nocookie.com");
            return "https".equalsIgnoreCase(uri.getScheme())
                    && trustedHost
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && uri.getUserInfo() == null
                    && uri.getPath() != null
                    && uri.getPath().matches("/embed/[A-Za-z0-9_-]{11}")
                    && uri.getQuery() == null
                    && uri.getFragment() == null;
        } catch (URISyntaxException ex) {
            return false;
        }
    }
}
