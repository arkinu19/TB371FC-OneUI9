package com.idm.fotaagent.enabler.ui.userinit;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java URL and inline link parser shared across release notes, notices,
 * install guidance, and bug-report chat bubbles. No Android SDK dependencies.
 */
final class WebLinkParser {
    static final int MAX_URL_LENGTH = 2048;

    private static final Pattern HREF_ATTR = Pattern.compile(
            "(?i)(?:^|\\s)href\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'<>`]+))");
    private static final Pattern MAILTO_ADDR = Pattern.compile(
            "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$");
    private static final Pattern HTML_ENTITY = Pattern.compile(
            "&(#x[0-9a-fA-F]{1,6}|#[0-9]{1,7}|amp|lt|gt|quot|apos|nbsp);");
    private static final Pattern END_ENTITY_STOP = Pattern.compile(
            "&(?:lt|gt|quot|apos|nbsp|#39|#x27|#34|#60|#62);", Pattern.CASE_INSENSITIVE);

    static final class Span {
        final int start;
        final int end;
        final String url;

        Span(int start, int end, String url) {
            this.start = start;
            this.end = end;
            this.url = url;
        }
    }

    static final class ParsedText {
        final String text;
        final List<Span> links;

        ParsedText(String text, List<Span> links) {
            this.text = text;
            this.links = links;
        }
    }

    private WebLinkParser() {}

    /**
     * Validates and normalizes a URL under the safe http/https/(optional)mailto policy.
     * Returns null for disallowed schemes, malformed URLs, credentials in authority, or control chars.
     */
    static String normalizeUrl(String raw, boolean allowMailto) {
        if (raw == null) return null;
        String s = decodeHtmlEntities(raw).trim();
        if (s.isEmpty() || s.length() > MAX_URL_LENGTH) return null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= 0x20 || c == 0x7F || c == '<' || c == '>' || c == '"') return null;
        }
        int colon = s.indexOf(':');
        if (colon <= 0) return null;
        String scheme = s.substring(0, colon).toLowerCase(Locale.ROOT);
        if ("http".equals(scheme) || "https".equals(scheme)) {
            if (s.length() < colon + 4 || s.charAt(colon + 1) != '/' || s.charAt(colon + 2) != '/') {
                return null;
            }
            String normalized = scheme + s.substring(colon);
            String encoded = percentEncodeForUri(normalized);
            if (encoded.length() > MAX_URL_LENGTH) return null;
            try {
                URI uri = new URI(encoded);
                String uriScheme = uri.getScheme();
                if (!"http".equals(uriScheme) && !"https".equals(uriScheme)) return null;
                if (uri.getRawUserInfo() != null) return null;
                String host = uri.getHost();
                if (!isValidHost(host)) return null;
                int port = uri.getPort();
                if (port != -1 && (port < 1 || port > 65535)) return null;
                return encoded;
            } catch (Exception e) {
                return null;
            }
        }
        if ("mailto".equals(scheme) && allowMailto) {
            String rest = s.substring(colon + 1);
            int q = rest.indexOf('?');
            String addr = q >= 0 ? rest.substring(0, q) : rest;
            if (!MAILTO_ADDR.matcher(addr).matches()) return null;
            String normalized = "mailto:" + rest;
            String encoded = percentEncodeForUri(normalized);
            if (encoded.length() > MAX_URL_LENGTH) return null;
            try {
                URI uri = new URI(encoded);
                if (!"mailto".equals(uri.getScheme())) return null;
                return encoded;
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    private static boolean isValidHost(String host) {
        if (host == null || host.isEmpty() || host.length() > 253) return false;
        if (host.startsWith("[") && host.endsWith("]")) {
            return host.length() > 2 && host.indexOf(':') > 0;
        }
        if (host.startsWith(".") || host.endsWith(".") || host.contains("..")) return false;
        if (host.indexOf('.') <= 0) return false;
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '-';
            if (!ok) return false;
        }
        return true;
    }

    static String percentEncodeForUri(String s) {
        int authEnd = s.length();
        int schemeSep = s.indexOf("://");
        if (schemeSep >= 0) {
            int p = schemeSep + 3;
            while (p < s.length()) {
                char ch = s.charAt(p);
                if (ch == '/' || ch == '?' || ch == '#') {
                    authEnd = p;
                    break;
                }
                p++;
            }
        } else {
            authEnd = 0;
        }
        StringBuilder sb = null;
        for (int i = 0; i < s.length(); i++) {
            int cp = s.codePointAt(i);
            int charCount = Character.charCount(cp);
            boolean mustEncode = cp >= 0x80
                    || (i >= authEnd && (cp == '[' || cp == ']' || cp == '{' || cp == '}'));
            if (!mustEncode) {
                if (sb != null) sb.append((char) cp);
            } else {
                if (sb == null) {
                    sb = new StringBuilder(s.length() + 16);
                    sb.append(s, 0, i);
                }
                String piece = new String(Character.toChars(cp));
                byte[] bytes = piece.getBytes(StandardCharsets.UTF_8);
                for (byte b : bytes) {
                    int v = b & 0xFF;
                    sb.append('%');
                    sb.append(hexDigit(v >>> 4));
                    sb.append(hexDigit(v & 0x0F));
                }
            }
            if (charCount == 2) i++;
        }
        return sb == null ? s : sb.toString();
    }

    private static char hexDigit(int v) {
        return (char) (v < 10 ? ('0' + v) : ('A' + (v - 10)));
    }

    static String decodeHtmlEntities(String s) {
        if (s == null || s.indexOf('&') < 0) return s == null ? "" : s;
        Matcher m = HTML_ENTITY.matcher(s);
        if (!m.find()) return s;
        StringBuilder out = new StringBuilder(s.length());
        int last = 0;
        do {
            out.append(s, last, m.start());
            String ent = m.group(1);
            String lower = ent.toLowerCase(Locale.ROOT);
            if ("amp".equals(lower)) out.append('&');
            else if ("lt".equals(lower)) out.append('<');
            else if ("gt".equals(lower)) out.append('>');
            else if ("quot".equals(lower)) out.append('"');
            else if ("apos".equals(lower)) out.append('\'');
            else if ("nbsp".equals(lower)) out.append('\u00A0');
            else if (lower.startsWith("#x")) {
                try {
                    int cp = Integer.parseInt(lower.substring(2), 16);
                    if (Character.isValidCodePoint(cp) && cp >= 0x20) out.appendCodePoint(cp);
                    else out.append(m.group(0));
                } catch (NumberFormatException ignored) {
                    out.append(m.group(0));
                }
            } else if (lower.startsWith("#")) {
                try {
                    int cp = Integer.parseInt(lower.substring(1), 10);
                    if (Character.isValidCodePoint(cp) && cp >= 0x20) out.appendCodePoint(cp);
                    else out.append(m.group(0));
                } catch (NumberFormatException ignored) {
                    out.append(m.group(0));
                }
            } else {
                out.append(m.group(0));
            }
            last = m.end();
        } while (m.find());
        out.append(s, last, s.length());
        return out.toString();
    }

    static String encodeHtmlAttr(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '"': sb.append("&quot;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                default: sb.append(c); break;
            }
        }
        return sb.toString();
    }

    /**
     * Finds bare http://, https:// (and optionally mailto:) URLs inside text[start, end).
     * Handles trailing punctuation, balanced parentheses/brackets, Korean/CJK boundaries,
     * and line breaks.
     */
    static List<Span> findBareLinks(CharSequence text, int start, int end, boolean allowMailto) {
        if (text == null || start < 0 || end <= start || end > text.length()) {
            return Collections.emptyList();
        }
        List<Span> result = null;
        int i = start;
        while (i < end) {
            int schemeLen = matchBareSchemeAt(text, i, end, allowMailto);
            if (schemeLen <= 0) {
                i++;
                continue;
            }
            if (i > start && isDisallowedBeforeBareUrl(text.charAt(i - 1))) {
                i += schemeLen;
                continue;
            }
            boolean isMailto = schemeLen == 7
                    && (text.charAt(i) == 'm' || text.charAt(i) == 'M');
            int scanEnd = isMailto
                    ? scanMailtoEnd(text, i + schemeLen, end)
                    : scanHttpEnd(text, i + schemeLen, end);
            int trimmedEnd = trimBareUrlEnd(text, i, scanEnd);
            if (trimmedEnd > i + schemeLen) {
                String candidate = text.subSequence(i, trimmedEnd).toString();
                String normalized = normalizeUrl(candidate, allowMailto);
                if (normalized != null) {
                    if (result == null) result = new ArrayList<>(4);
                    result.add(new Span(i, trimmedEnd, normalized));
                    i = trimmedEnd;
                    continue;
                }
            }
            i += schemeLen;
        }
        return result == null ? Collections.emptyList() : result;
    }

    private static int matchBareSchemeAt(CharSequence s, int idx, int end, boolean allowMailto) {
        char c = s.charAt(idx);
        if (c == 'h' || c == 'H') {
            if (regionMatchesIgnoreCase(s, idx, end, "https://")) return 8;
            if (regionMatchesIgnoreCase(s, idx, end, "http://")) return 7;
        } else if (allowMailto && (c == 'm' || c == 'M')) {
            if (regionMatchesIgnoreCase(s, idx, end, "mailto:")) return 7;
        }
        return 0;
    }

    private static boolean regionMatchesIgnoreCase(CharSequence s, int idx, int end, String lit) {
        int len = lit.length();
        if (idx + len > end) return false;
        for (int k = 0; k < len; k++) {
            char a = s.charAt(idx + k);
            char b = lit.charAt(k);
            if (a != b && Character.toLowerCase(a) != b) return false;
        }
        return true;
    }

    private static boolean isDisallowedBeforeBareUrl(char prev) {
        if ((prev >= 'a' && prev <= 'z') || (prev >= 'A' && prev <= 'Z')
                || (prev >= '0' && prev <= '9')) {
            return true;
        }
        return prev == '=' || prev == '"' || prev == '\'' || prev == '/' || prev == '>' || prev == '@';
    }

    private static int scanHttpEnd(CharSequence text, int hostStart, int limit) {
        int i = hostStart;
        // 1. Scan authority/host using strict ASCII host chars so Korean/CJK particles
        //    immediately after the host (e.g. "https://example.com에서") cleanly split.
        while (i < limit) {
            char c = text.charAt(i);
            if (c == '/' || c == '?' || c == '#') break;
            if (isAsciiHostChar(c)) {
                i++;
            } else {
                return i;
            }
        }
        // 2. Scan path/query/fragment using RFC 3986 ASCII URL characters.
        //    Stops at whitespace, line breaks, quotes, angle brackets, backticks, backslashes,
        //    or non-ASCII characters (so Korean particles like "https://example.com/a에서" split).
        while (i < limit) {
            char c = text.charAt(i);
            if (!isAsciiUrlBodyChar(c)) break;
            if (c == '&') {
                // Stop before HTML delimiter entities like &lt; &gt; &quot; &nbsp;
                int subEnd = Math.min(limit, i + 8);
                String probe = text.subSequence(i, subEnd).toString();
                if (END_ENTITY_STOP.matcher(probe).lookingAt()) break;
            }
            i++;
        }
        return i;
    }

    private static int scanMailtoEnd(CharSequence text, int bodyStart, int limit) {
        int i = bodyStart;
        while (i < limit) {
            char c = text.charAt(i);
            if (!isAsciiUrlBodyChar(c)) break;
            i++;
        }
        return i;
    }

    private static boolean isAsciiHostChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || c == '.' || c == '-' || c == ':' || c == '[' || c == ']';
    }

    private static boolean isAsciiUrlBodyChar(char c) {
        if (c <= 0x20 || c >= 0x7F) return false;
        switch (c) {
            case '<':
            case '>':
            case '"':
            case '`':
            case '\\':
            case '^':
            case '|':
                return false;
            default:
                return true;
        }
    }

    private static int trimBareUrlEnd(CharSequence text, int start, int end) {
        int cur = end;
        while (cur > start) {
            char last = text.charAt(cur - 1);
            if (last == '.' || last == ',' || last == ';' || last == ':'
                    || last == '!' || last == '?' || last == '\'' || last == '"') {
                cur--;
                continue;
            }
            if (last == ')' && hasExcessClosing(text, start, cur, '(', ')')) {
                cur--;
                continue;
            }
            if (last == ']' && hasExcessClosing(text, start, cur, '[', ']')) {
                cur--;
                continue;
            }
            if (last == '}' && hasExcessClosing(text, start, cur, '{', '}')) {
                cur--;
                continue;
            }
            break;
        }
        return cur;
    }

    private static boolean hasExcessClosing(CharSequence text, int start, int end, char open, char close) {
        int opens = 0, closes = 0;
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);
            if (c == open) opens++;
            else if (c == close) closes++;
        }
        return closes > opens;
    }

    /**
     * Checks whether a Markdown image ![alt](url) starts at idx.
     * Returns the index right after the closing ')' or -1 if not an image.
     */
    static int matchMarkdownImageEnd(String text, int bangIdx) {
        if (bangIdx < 0 || bangIdx + 1 >= text.length() || text.charAt(bangIdx) != '!'
                || text.charAt(bangIdx + 1) != '[') {
            return -1;
        }
        if (isEscaped(text, bangIdx)) return -1;
        return matchBracketParenEnd(text, bangIdx + 1, null);
    }

    /**
     * Matches a Markdown link [label](url) starting at openBracketIdx.
     * Rejects Markdown images (![...](...)) and escaped brackets (\[...).
     * Supports balanced parentheses inside the URL and backslash escapes.
     * If matched, writes unescaped label to outLabelUrl[0] and raw url to outLabelUrl[1],
     * and returns the index right after the closing ')'. Otherwise returns -1.
     */
    static int matchMarkdownLinkEnd(String text, int openBracketIdx, String[] outLabelUrl) {
        if (openBracketIdx < 0 || openBracketIdx >= text.length()
                || text.charAt(openBracketIdx) != '[') {
            return -1;
        }
        if (openBracketIdx > 0 && text.charAt(openBracketIdx - 1) == '!'
                && !isEscaped(text, openBracketIdx - 1)) {
            return -1;
        }
        if (isEscaped(text, openBracketIdx)) return -1;
        return matchBracketParenEnd(text, openBracketIdx, outLabelUrl);
    }

    private static int matchBracketParenEnd(String text, int openBracketIdx, String[] outLabelUrl) {
        int len = text.length();
        int i = openBracketIdx + 1;
        int bracketDepth = 1;
        int labelLimit = Math.min(len, openBracketIdx + 302);
        int closeBracket = -1;
        while (i < labelLimit) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r') return -1;
            if (c == '\\' && i + 1 < labelLimit) {
                i += 2;
                continue;
            }
            if (c == '[') bracketDepth++;
            else if (c == ']') {
                bracketDepth--;
                if (bracketDepth == 0) {
                    closeBracket = i;
                    break;
                }
            }
            i++;
        }
        if (closeBracket < 0 || closeBracket == openBracketIdx + 1) return -1;
        if (closeBracket + 1 >= len || text.charAt(closeBracket + 1) != '(') return -1;

        int urlStart = closeBracket + 2;
        int urlLimit = Math.min(len, urlStart + MAX_URL_LENGTH + 4);
        int j = urlStart;
        boolean angleWrapped = j < urlLimit && text.charAt(j) == '<';
        if (angleWrapped) {
            j++;
            int closeAngle = -1;
            while (j < urlLimit) {
                char c = text.charAt(j);
                if (c == '\n' || c == '\r' || c == '<') return -1;
                if (c == '>') {
                    closeAngle = j;
                    break;
                }
                j++;
            }
            if (closeAngle < 0 || closeAngle + 1 >= len || text.charAt(closeAngle + 1) != ')') {
                return -1;
            }
            if (outLabelUrl != null) {
                outLabelUrl[0] = unescapeMarkdown(text.substring(openBracketIdx + 1, closeBracket));
                outLabelUrl[1] = text.substring(urlStart + 1, closeAngle).trim();
            }
            return closeAngle + 2;
        }

        int parenDepth = 1;
        int closeParen = -1;
        while (j < urlLimit) {
            char c = text.charAt(j);
            if (c <= 0x20) return -1;
            if (c == '\\' && j + 1 < urlLimit) {
                j += 2;
                continue;
            }
            if (c == '(') {
                parenDepth++;
            } else if (c == ')') {
                parenDepth--;
                if (parenDepth == 0) {
                    closeParen = j;
                    break;
                }
            }
            j++;
        }
        if (closeParen <= urlStart) return -1;
        if (outLabelUrl != null) {
            outLabelUrl[0] = unescapeMarkdown(text.substring(openBracketIdx + 1, closeBracket));
            outLabelUrl[1] = unescapeMarkdownUrl(text.substring(urlStart, closeParen));
        }
        return closeParen + 1;
    }

    /**
     * Matches an HTML anchor tag <a ... href="...">label</a> starting at openTagIdx.
     * Returns the index right after </a> or -1 if not a well-formed anchor.
     */
    static int matchHtmlAnchorEnd(String text, int openTagIdx, String[] outLabelUrl) {
        int len = text.length();
        if (openTagIdx < 0 || openTagIdx + 4 >= len || text.charAt(openTagIdx) != '<') return -1;
        char aChar = text.charAt(openTagIdx + 1);
        if (aChar != 'a' && aChar != 'A') return -1;
        char afterA = text.charAt(openTagIdx + 2);
        if (afterA != ' ' && afterA != '\t' && afterA != '\r' && afterA != '\n') return -1;

        int gt = findTagClose(text, openTagIdx + 2);
        if (gt < 0) return -1;
        String attrs = text.substring(openTagIdx + 2, gt);
        Matcher hm = HREF_ATTR.matcher(attrs);
        String href = null;
        if (hm.find()) {
            href = hm.group(1) != null ? hm.group(1)
                    : (hm.group(2) != null ? hm.group(2) : hm.group(3));
        }
        int closeStart = findClosingAnchor(text, gt + 1);
        if (closeStart < 0) return -1;
        int closeEnd = text.indexOf('>', closeStart);
        if (closeEnd < 0) return -1;

        String inner = text.substring(gt + 1, closeStart);
        if (outLabelUrl != null) {
            outLabelUrl[0] = decodeHtmlEntities(inner);
            outLabelUrl[1] = href == null ? "" : decodeHtmlEntities(href);
        }
        return closeEnd + 1;
    }

    private static int findTagClose(String text, int start) {
        char quote = 0;
        int limit = Math.min(text.length(), start + MAX_URL_LENGTH + 256);
        for (int i = start; i < limit; i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '>') {
                return i;
            }
        }
        return -1;
    }

    private static int findClosingAnchor(String text, int start) {
        int len = text.length();
        int limit = Math.min(len, start + 1024);
        for (int i = start; i + 3 < limit; i++) {
            if (text.charAt(i) == '<' && text.charAt(i + 1) == '/'
                    && (text.charAt(i + 2) == 'a' || text.charAt(i + 2) == 'A')) {
                int j = i + 3;
                while (j < limit && (text.charAt(j) == ' ' || text.charAt(j) == '\t')) j++;
                if (j < limit && text.charAt(j) == '>') return i;
            }
        }
        return -1;
    }

    static boolean isEscaped(String text, int idx) {
        int bs = 0;
        for (int i = idx - 1; i >= 0 && text.charAt(i) == '\\'; i--) bs++;
        return (bs & 1) == 1;
    }

    static String unescapeMarkdown(String s) {
        if (s == null || s.indexOf('\\') < 0) return s == null ? "" : s;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length() && isMarkdownEscapable(s.charAt(i + 1))) {
                sb.append(s.charAt(i + 1));
                i++;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String unescapeMarkdownUrl(String s) {
        if (s == null || s.indexOf('\\') < 0) return s == null ? "" : s;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(i + 1);
                if (n == '(' || n == ')' || n == '[' || n == ']' || n == '\\') {
                    sb.append(n);
                    i++;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static boolean isMarkdownEscapable(char c) {
        return c == '\\' || c == '[' || c == ']' || c == '(' || c == ')'
                || c == '*' || c == '_' || c == '`' || c == '~' || c == '!';
    }

    /**
     * Parses plain text (e.g. install guidance, headers, plain summaries) into display text
     * plus non-overlapping safe link spans. Preserves fenced code blocks, inline code,
     * and Markdown images without turning their contents into links.
     */
    static ParsedText parsePlainText(String raw, boolean allowMailto) {
        if (raw == null || raw.isEmpty()) {
            return new ParsedText("", Collections.emptyList());
        }
        StringBuilder out = new StringBuilder(raw.length());
        List<Span> links = new ArrayList<>();
        String[] pair = new String[2];
        int len = raw.length();
        int plainStart = 0;
        int i = 0;

        while (i < len) {
            // 1. Fenced code blocks at start of line (``` or ~~~)
            if ((i == 0 || raw.charAt(i - 1) == '\n') && isFenceStart(raw, i)) {
                flushPlainSegment(raw, plainStart, i, out, links, allowMailto);
                int fenceEnd = findFenceEnd(raw, i);
                out.append(raw, i, fenceEnd);
                i = fenceEnd;
                plainStart = i;
                continue;
            }
            char c = raw.charAt(i);
            // 2. Inline code `...`
            if (c == '`' && !isEscaped(raw, i)) {
                int closeTick = findInlineCodeEnd(raw, i);
                if (closeTick > i) {
                    flushPlainSegment(raw, plainStart, i, out, links, allowMailto);
                    out.append(raw, i, closeTick);
                    i = closeTick;
                    plainStart = i;
                    continue;
                }
            }
            // 3. Markdown image ![alt](url) -> keep verbatim, do not linkify its URL
            if (c == '!' && i + 1 < len && raw.charAt(i + 1) == '[') {
                int imgEnd = matchMarkdownImageEnd(raw, i);
                if (imgEnd > i) {
                    flushPlainSegment(raw, plainStart, i, out, links, allowMailto);
                    out.append(raw, i, imgEnd);
                    i = imgEnd;
                    plainStart = i;
                    continue;
                }
            }
            // 4. Markdown link [label](url)
            if (c == '[') {
                int mdEnd = matchMarkdownLinkEnd(raw, i, pair);
                if (mdEnd > i) {
                    flushPlainSegment(raw, plainStart, i, out, links, allowMailto);
                    String label = pair[0];
                    String safe = normalizeUrl(pair[1], allowMailto);
                    int s = out.length();
                    out.append(label);
                    if (safe != null && out.length() > s) {
                        links.add(new Span(s, out.length(), safe));
                    }
                    i = mdEnd;
                    plainStart = i;
                    continue;
                }
            }
            // 5. HTML anchor <a href="...">label</a>
            if (c == '<' && i + 3 < len && (raw.charAt(i + 1) == 'a' || raw.charAt(i + 1) == 'A')) {
                int aEnd = matchHtmlAnchorEnd(raw, i, pair);
                if (aEnd > i) {
                    flushPlainSegment(raw, plainStart, i, out, links, allowMailto);
                    String label = pair[0];
                    String safe = normalizeUrl(pair[1], allowMailto);
                    int s = out.length();
                    out.append(label);
                    if (safe != null && out.length() > s) {
                        links.add(new Span(s, out.length(), safe));
                    }
                    i = aEnd;
                    plainStart = i;
                    continue;
                }
            }
            i++;
        }
        flushPlainSegment(raw, plainStart, len, out, links, allowMailto);
        return new ParsedText(out.toString(), links);
    }

    private static void flushPlainSegment(String raw, int start, int end,
                                          StringBuilder out, List<Span> links, boolean allowMailto) {
        if (end <= start) return;
        int baseOffset = out.length();
        out.append(raw, start, end);
        List<Span> bare = findBareLinks(raw, start, end, allowMailto);
        for (Span sp : bare) {
            links.add(new Span(baseOffset + (sp.start - start), baseOffset + (sp.end - start), sp.url));
        }
    }

    private static boolean isFenceStart(String s, int lineStart) {
        int i = lineStart;
        int spaces = 0;
        while (i < s.length() && s.charAt(i) == ' ' && spaces < 3) {
            i++;
            spaces++;
        }
        if (i + 2 >= s.length()) return false;
        char ch = s.charAt(i);
        return (ch == '`' || ch == '~') && s.charAt(i + 1) == ch && s.charAt(i + 2) == ch;
    }

    private static int findFenceEnd(String s, int lineStart) {
        int i = lineStart;
        while (i < s.length() && s.charAt(i) == ' ') i++;
        char ch = s.charAt(i);
        int nl = s.indexOf('\n', i);
        if (nl < 0) return s.length();
        int cur = nl + 1;
        while (cur < s.length()) {
            int nextNl = s.indexOf('\n', cur);
            int lineEnd = nextNl < 0 ? s.length() : nextNl;
            int t = cur;
            while (t < lineEnd && (s.charAt(t) == ' ' || s.charAt(t) == '\t')) t++;
            if (t + 2 < lineEnd && s.charAt(t) == ch && s.charAt(t + 1) == ch && s.charAt(t + 2) == ch) {
                return nextNl < 0 ? s.length() : nextNl + 1;
            }
            if (nextNl < 0) break;
            cur = nextNl + 1;
        }
        return s.length();
    }

    private static int findInlineCodeEnd(String s, int openTick) {
        int close = s.indexOf('`', openTick + 1);
        if (close <= openTick + 1) return -1;
        for (int k = openTick + 1; k < close; k++) {
            char c = s.charAt(k);
            if (c == '\n' || c == '\r') return -1;
        }
        return close + 1;
    }
}
