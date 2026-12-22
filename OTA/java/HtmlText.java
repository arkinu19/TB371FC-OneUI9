package com.idm.fotaagent.enabler.ui.userinit;

import android.graphics.Typeface;
import android.text.Html;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.URLSpan;
import android.widget.TextView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders GitHub-flavored Markdown and safe inline HTML (including headings,
 * font sizes, weights, colors, links, lists, and code blocks) inside TextViews.
 */
final class HtmlText {
    private static final Pattern HTML_TAG =
            Pattern.compile("</?[a-zA-Z][a-zA-Z0-9]*(\\s[^>]*)?/?>");
    private static final Pattern MD_HINT = Pattern.compile(
            "(?m)(^\\s{0,3}#{1,6}\\s+|^\\s*[-*]\\s+|^\\s*>\\s+|^\\s*(?:---|\\*\\*\\*|___)\\s*$|^\\s*\\|.*\\|\\s*$)"
                    + "|\\*\\*[^\\n]+?\\*\\*|~~[^\\n]+?~~|`[^`\\n]+`|```|\\[[^\\]\\n]+\\]\\((?:https?://|mailto:)[^)\\s]+\\)|https?://");
    private static final Pattern STRIP_DANGEROUS =
            Pattern.compile("<(script|style)[^>]*>.*?</\\1>",
                    Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern FENCE_CODE =
            Pattern.compile("```[^\\n]*\\r?\\n?([\\s\\S]*?)```");
    private static final Pattern INLINE_CODE =
            Pattern.compile("`([^`\\n]+)`");
    private static final Pattern MD_LINK =
            Pattern.compile("\\[([^\\]\\n]+)\\]\\(((?:https?://|mailto:)[^)\\s]+)\\)");
    private static final Pattern HEADING =
            Pattern.compile("^\\s{0,3}(#{1,6})\\s+(.*)$");
    private static final Pattern LIST_ITEM =
            Pattern.compile("^(\\s*)[-*]\\s+(.*)$");
    private static final Pattern BLOCKQUOTE =
            Pattern.compile("^\\s*>\\s?(.*)$");
    private static final Pattern HR_LINE =
            Pattern.compile("^\\s*(?:---|\\*\\*\\*|___)\\s*$");
    private static final Pattern TABLE_SEP =
            Pattern.compile("^\\s*\\|?(?:\\s*:?-{2,}:?\\s*\\|)+\\s*:?-{2,}:?\\s*\\|?\\s*$");
    private static final Pattern TABLE_ROW =
            Pattern.compile("^\\s*\\|(.+)\\|\\s*$");
    private static final Pattern BOLD_STAR =
            Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern BOLD_UNDER =
            Pattern.compile("(?<!\\w)__(.+?)__(?!\\w)");
    private static final Pattern STRIKE =
            Pattern.compile("~~(.+?)~~");
    private static final Pattern ITALIC_STAR =
            Pattern.compile("(?<!\\*)\\*(?!\\s)([^\\*\\n]+?)(?<!\\s)\\*(?!\\*)");
    private static final Pattern ITALIC_UNDER =
            Pattern.compile("(?<!\\w)_(?!\\s)([^_\\n]+?)(?<!\\s)_(?!\\w)");
    private static final Pattern END_BLOCK_TAG =
            Pattern.compile("</?(?:p|div|br|ul|ol|li|blockquote|table|tr|td|th|hr)\\b[^>]*>\\s*$",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern BARE_URL =
            Pattern.compile("(?<![=\"'/>])(https?://[^\\s<>\"'\\]\\)]+)");
    private static final Pattern TAG_TOKEN =
            Pattern.compile("<(/?)([a-zA-Z][a-zA-Z0-9]*)([^>]*)>");
    private static final Pattern ATTR_STYLE =
            Pattern.compile("\\bstyle\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR_FONT_SIZE =
            Pattern.compile("\\bsize\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([+-]?\\d+))", Pattern.CASE_INSENSITIVE);
    private static final Pattern CSS_FONT_SIZE =
            Pattern.compile("font-size\\s*:\\s*([^;]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CSS_FONT_WEIGHT =
            Pattern.compile("font-weight\\s*:\\s*([^;]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CSS_NUM_UNIT =
            Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)\\s*(px|sp|pt|em|rem|%)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern STRAY_MARKER =
            Pattern.compile("[\\uE010\\uE012]\\d+[\\uE011\\uE013]");

    private static final class StyleSpec {
        final float scale;
        final int sp;
        final boolean bold;
        StyleSpec(float scale, int sp, boolean bold) {
            this.scale = scale;
            this.sp = sp;
            this.bold = bold;
        }
        boolean isEmpty() {
            return sp <= 0 && (scale <= 0f || scale == 1f) && !bold;
        }
    }

    private static final class TagFrame {
        final String tag;
        final String closer;
        final boolean replaceClosingTag;
        TagFrame(String tag, String closer, boolean replaceClosingTag) {
            this.tag = tag;
            this.closer = closer;
            this.replaceClosingTag = replaceClosingTag;
        }
    }

    private HtmlText() {}

    static boolean hasFormatting(String raw) {
        if (raw == null || raw.isEmpty()) return false;
        return HTML_TAG.matcher(raw).find() || MD_HINT.matcher(raw).find();
    }

    private static boolean isSafeScheme(String url) {
        if (url == null) return false;
        String lower = url.trim().toLowerCase(Locale.ROOT);
        return lower.startsWith("http://")
                || lower.startsWith("https://")
                || lower.startsWith("mailto:");
    }

    static CharSequence render(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        if (!hasFormatting(raw)) return raw;

        String clean = STRIP_DANGEROUS.matcher(raw).replaceAll("");
        clean = clean.replace("\r\n", "\n").replace("\r", "\n");

        // 1. Protect code blocks & inline code from Markdown/HTML parsing
        List<String> protectedTokens = new ArrayList<>();
        clean = extractCode(FENCE_CODE, clean, protectedTokens, true);
        clean = extractCode(INLINE_CODE, clean, protectedTokens, false);

        // 2. Convert Markdown links [text](url) -> <a href="url">text</a>
        Matcher linkM = MD_LINK.matcher(clean);
        StringBuffer linkSb = new StringBuffer();
        while (linkM.find()) {
            String label = linkM.group(1);
            String url = linkM.group(2);
            if (isSafeScheme(url)) {
                String safeUrl = TextUtils.htmlEncode(url);
                linkM.appendReplacement(linkSb, Matcher.quoteReplacement("<a href=\"" + safeUrl + "\">" + label + "</a>"));
            } else {
                linkM.appendReplacement(linkSb, Matcher.quoteReplacement(label));
            }
        }
        linkM.appendTail(linkSb);
        clean = linkSb.toString();

        // 3. Collect style markers for <h1>..<h6>, <font size>, and style="font-size/weight"
        List<StyleSpec> styles = new ArrayList<>();
        clean = expandStyledTags(clean, styles);

        // 4. Process line-level & inline Markdown constructs
        String[] lines = clean.split("\n", -1);
        List<String> outLines = new ArrayList<>(lines.length);
        for (String line : lines) {
            if (TABLE_SEP.matcher(line).matches()) {
                continue;
            }
            if (HR_LINE.matcher(line).matches()) {
                outLines.add("<font color=\"#888888\">────────────</font>");
                continue;
            }
            Matcher hm = HEADING.matcher(line);
            if (hm.matches()) {
                int level = hm.group(1).length();
                String inner = formatInline(hm.group(2).trim());
                int id = styles.size();
                styles.add(new StyleSpec(headingScale(level), 0, true));
                outLines.add(openMarker(id) + inner + closeMarker(id));
                continue;
            }
            Matcher qm = BLOCKQUOTE.matcher(line);
            if (qm.matches()) {
                outLines.add("<i><font color=\"#64748B\">│ </font>" + formatInline(qm.group(1)) + "</i>");
                continue;
            }
            Matcher lm = LIST_ITEM.matcher(line);
            if (lm.matches()) {
                int indent = lm.group(1).length();
                String pad = indent >= 2 ? "&nbsp;&nbsp;&nbsp;&nbsp;" : "&nbsp;&nbsp;";
                String item = lm.group(2);
                if (item.startsWith("[ ] ")) item = "☐ " + item.substring(4);
                else if (item.startsWith("[x] ") || item.startsWith("[X] ")) item = "☑ " + item.substring(4);
                outLines.add(pad + "• " + formatInline(item));
                continue;
            }
            Matcher tm = TABLE_ROW.matcher(line);
            if (tm.matches()) {
                String[] cells = tm.group(1).split("\\|");
                StringBuilder row = new StringBuilder();
                for (String cell : cells) {
                    String trimmed = cell.trim();
                    if (!trimmed.isEmpty()) {
                        if (row.length() > 0) row.append("  ·  ");
                        row.append(formatInline(trimmed));
                    }
                }
                outLines.add(row.toString());
                continue;
            }
            outLines.add(formatInline(line));
        }
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < outLines.size(); i++) {
            String outLine = outLines.get(i);
            joined.append(outLine);
            if (i + 1 < outLines.size()) {
                joined.append(END_BLOCK_TAG.matcher(outLine).find() ? "\n" : "<br>");
            }
        }
        clean = joined.toString();

        // 5. Restore protected code spans/blocks
        for (int i = 0; i < protectedTokens.size(); i++) {
            clean = clean.replace("\uE000CODE" + i + "\uE001", protectedTokens.get(i));
        }

        Spanned spanned = Html.fromHtml(clean, Html.FROM_HTML_MODE_COMPACT);
        SpannableStringBuilder ssb = new SpannableStringBuilder(spanned);

        // 6. Apply RelativeSizeSpan / AbsoluteSizeSpan / StyleSpan directly (bypasses TagSoup schema limits)
        applyStyleMarkers(ssb, styles);

        URLSpan[] spans = ssb.getSpans(0, ssb.length(), URLSpan.class);
        for (URLSpan span : spans) {
            if (!isSafeScheme(span.getURL())) {
                ssb.removeSpan(span);
            }
        }

        int end = ssb.length();
        while (end > 0 && ssb.charAt(end - 1) == '\n') {
            end--;
        }
        if (end < ssb.length()) {
            ssb.delete(end, ssb.length());
        }
        return ssb;
    }

    private static String openMarker(int id) {
        return "\uE010" + id + "\uE011";
    }

    private static String closeMarker(int id) {
        return "\uE012" + id + "\uE013";
    }

    private static void applyStyleMarkers(SpannableStringBuilder ssb, List<StyleSpec> styles) {
        for (int id = 0; id < styles.size(); id++) {
            StyleSpec spec = styles.get(id);
            String open = openMarker(id);
            String close = closeMarker(id);
            int oIdx = TextUtils.indexOf(ssb, open);
            if (oIdx >= 0) {
                ssb.delete(oIdx, oIdx + open.length());
            }
            int cIdx = TextUtils.indexOf(ssb, close, oIdx >= 0 ? oIdx : 0);
            if (cIdx >= 0) {
                ssb.delete(cIdx, cIdx + close.length());
            }
            if (oIdx >= 0 && cIdx > oIdx) {
                if (spec.sp > 0) {
                    ssb.setSpan(new AbsoluteSizeSpan(spec.sp, true), oIdx, cIdx,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else if (spec.scale > 0f && spec.scale != 1f) {
                    ssb.setSpan(new RelativeSizeSpan(spec.scale), oIdx, cIdx,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                if (spec.bold) {
                    ssb.setSpan(new StyleSpan(Typeface.BOLD), oIdx, cIdx,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
        }
        // Clean up any stray markers caused by malformed HTML nesting
        Matcher stray = STRAY_MARKER.matcher(ssb.toString());
        int offset = 0;
        while (stray.find()) {
            int start = stray.start() - offset;
            int end = stray.end() - offset;
            ssb.delete(start, end);
            offset += (end - start);
        }
    }

    private static float headingScale(int level) {
        switch (level) {
            case 1: return 1.65f;
            case 2: return 1.42f;
            case 3: return 1.24f;
            case 4: return 1.12f;
            case 5: return 0.95f;
            default: return 0.85f;
        }
    }

    private static String expandStyledTags(String html, List<StyleSpec> styles) {
        Matcher m = TAG_TOKEN.matcher(html);
        StringBuilder out = new StringBuilder(html.length() + 64);
        Deque<TagFrame> stack = new ArrayDeque<>();
        int last = 0;
        while (m.find()) {
            out.append(html, last, m.start());
            last = m.end();

            boolean closing = "/".equals(m.group(1));
            String tagName = m.group(2).toLowerCase(Locale.ROOT);
            String attrs = m.group(3);
            boolean selfClosing = !closing && attrs.trim().endsWith("/");

            if (closing) {
                while (!stack.isEmpty()) {
                    TagFrame frame = stack.pop();
                    if (frame.tag.equals(tagName)) {
                        if (frame.replaceClosingTag) {
                            out.append(frame.closer);
                        } else {
                            out.append(frame.closer).append(m.group(0));
                        }
                        break;
                    }
                    out.append(frame.closer);
                }
                continue;
            }

            boolean isHeading = tagName.length() == 2 && tagName.charAt(0) == 'h'
                    && tagName.charAt(1) >= '1' && tagName.charAt(1) <= '6';
            if (isHeading) {
                int level = tagName.charAt(1) - '0';
                StyleSpec inlineSpec = parseStyleSpec(tagName, attrs);
                StyleSpec headingSpec = new StyleSpec(
                        inlineSpec.scale > 0f || inlineSpec.sp > 0 ? inlineSpec.scale : headingScale(level),
                        inlineSpec.sp,
                        true);
                int id = styles.size();
                styles.add(headingSpec);
                // Keep attributes via <span style="..."> if style was provided (e.g. color)
                boolean hasStyle = ATTR_STYLE.matcher(attrs).find();
                if (hasStyle) out.append("<span").append(attrs).append('>');
                out.append(openMarker(id));
                String closeStr = closeMarker(id) + (hasStyle ? "</span>" : "") + "<br>";
                if (selfClosing) {
                    out.append(closeStr);
                } else {
                    stack.push(new TagFrame(tagName, closeStr, true));
                }
                continue;
            }

            out.append(m.group(0));
            if (selfClosing) {
                continue;
            }

            StyleSpec spec = parseStyleSpec(tagName, attrs);
            if (!spec.isEmpty()) {
                int id = styles.size();
                styles.add(spec);
                out.append(openMarker(id));
                stack.push(new TagFrame(tagName, closeMarker(id), false));
            } else {
                stack.push(new TagFrame(tagName, "", false));
            }
        }
        out.append(html, last, html.length());
        while (!stack.isEmpty()) {
            out.append(stack.pop().closer);
        }
        return out.toString();
    }

    private static StyleSpec parseStyleSpec(String tagName, String attrs) {
        if (attrs == null || attrs.isEmpty()) return new StyleSpec(0f, 0, false);
        float scale = 0f;
        int sp = 0;
        boolean bold = false;

        if ("font".equals(tagName)) {
            Matcher fm = ATTR_FONT_SIZE.matcher(attrs);
            if (fm.find()) {
                String rawSize = fm.group(1) != null ? fm.group(1)
                        : (fm.group(2) != null ? fm.group(2) : fm.group(3));
                float s = htmlFontSizeScale(rawSize);
                if (s > 0f && s != 1f) scale = s;
            }
        }

        Matcher sm = ATTR_STYLE.matcher(attrs);
        if (sm.find()) {
            String style = sm.group(1) != null ? sm.group(1) : sm.group(2);
            if (style != null) {
                Matcher fsz = CSS_FONT_SIZE.matcher(style);
                if (fsz.find()) {
                    String val = fsz.group(1).trim().toLowerCase(Locale.ROOT);
                    int parsedSp = parseCssSp(val);
                    if (parsedSp > 0) {
                        sp = parsedSp;
                        scale = 0f;
                    } else {
                        float parsedScale = parseCssScale(val);
                        if (parsedScale > 0f && parsedScale != 1f) scale = parsedScale;
                    }
                }
                Matcher fw = CSS_FONT_WEIGHT.matcher(style);
                if (fw.find()) {
                    String w = fw.group(1).trim().toLowerCase(Locale.ROOT);
                    if ("bold".equals(w) || "bolder".equals(w) || isBoldNumericWeight(w)) {
                        bold = true;
                    }
                }
            }
        }
        return new StyleSpec(scale, sp, bold);
    }

    private static boolean isBoldNumericWeight(String w) {
        try {
            return Integer.parseInt(w) >= 600;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static float htmlFontSizeScale(String raw) {
        if (raw == null) return 0f;
        String s = raw.trim();
        int level;
        try {
            if (s.startsWith("+")) level = 3 + Integer.parseInt(s.substring(1));
            else if (s.startsWith("-")) level = 3 - Integer.parseInt(s.substring(1));
            else level = Integer.parseInt(s);
        } catch (NumberFormatException ignored) {
            return 0f;
        }
        level = Math.max(1, Math.min(7, level));
        switch (level) {
            case 1: return 0.72f;
            case 2: return 0.85f;
            case 3: return 1.00f;
            case 4: return 1.18f;
            case 5: return 1.40f;
            case 6: return 1.68f;
            default: return 2.05f;
        }
    }

    private static int parseCssSp(String val) {
        if (val == null || val.isEmpty()) return 0;
        Matcher m = CSS_NUM_UNIT.matcher(val);
        if (!m.matches()) return 0;
        float num;
        try {
            num = Float.parseFloat(m.group(1));
        } catch (NumberFormatException ignored) {
            return 0;
        }
        String unit = m.group(2).toLowerCase(Locale.ROOT);
        if ("px".equals(unit) || "sp".equals(unit) || "pt".equals(unit)) {
            if ("pt".equals(unit)) num *= 1.333f;
            return Math.max(9, Math.min(64, Math.round(num)));
        }
        return 0;
    }

    private static float parseCssScale(String val) {
        if (val == null || val.isEmpty()) return 0f;
        switch (val) {
            case "xx-small": return 0.70f;
            case "x-small": return 0.80f;
            case "small":
            case "smaller": return 0.88f;
            case "medium": return 1.00f;
            case "large":
            case "larger": return 1.22f;
            case "x-large": return 1.48f;
            case "xx-large": return 1.80f;
        }
        Matcher m = CSS_NUM_UNIT.matcher(val);
        if (!m.matches()) return 0f;
        float num;
        try {
            num = Float.parseFloat(m.group(1));
        } catch (NumberFormatException ignored) {
            return 0f;
        }
        String unit = m.group(2).toLowerCase(Locale.ROOT);
        if ("em".equals(unit) || "rem".equals(unit)) {
            return Math.max(0.55f, Math.min(3.5f, num));
        }
        if ("%".equals(unit)) {
            return Math.max(0.55f, Math.min(3.5f, num / 100f));
        }
        return 0f;
    }

    private static String formatInline(String line) {
        if (line == null || line.isEmpty()) return "";
        String s = BOLD_STAR.matcher(line).replaceAll("<b>$1</b>");
        s = BOLD_UNDER.matcher(s).replaceAll("<b>$1</b>");
        s = STRIKE.matcher(s).replaceAll("<s>$1</s>");
        s = ITALIC_STAR.matcher(s).replaceAll("<i>$1</i>");
        s = ITALIC_UNDER.matcher(s).replaceAll("<i>$1</i>");

        Matcher bareM = BARE_URL.matcher(s);
        StringBuffer bareSb = new StringBuffer();
        while (bareM.find()) {
            String url = bareM.group(1);
            String trailing = "";
            while (url.length() > 1 && (url.endsWith(".") || url.endsWith(",") || url.endsWith(";"))) {
                trailing = url.charAt(url.length() - 1) + trailing;
                url = url.substring(0, url.length() - 1);
            }
            String safeUrl = TextUtils.htmlEncode(url);
            bareM.appendReplacement(bareSb, Matcher.quoteReplacement("<a href=\"" + safeUrl + "\">" + safeUrl + "</a>" + trailing));
        }
        bareM.appendTail(bareSb);
        return bareSb.toString();
    }

    private static String extractCode(Pattern pattern, String input, List<String> tokens, boolean block) {
        Matcher m = pattern.matcher(input);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String code = m.group(1);
            String encoded = TextUtils.htmlEncode(code == null ? "" : code.trim());
            if (block) {
                encoded = "<br><tt>" + encoded.replace("\n", "<br>") + "</tt><br>";
            } else {
                encoded = "<tt>" + encoded + "</tt>";
            }
            String key = "\uE000CODE" + tokens.size() + "\uE001";
            tokens.add(encoded);
            m.appendReplacement(sb, Matcher.quoteReplacement(key));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    static void apply(TextView tv, String raw, int linkColor) {
        CharSequence rendered = render(raw);
        tv.setText(rendered);
        tv.setLinkTextColor(linkColor);
        if (rendered instanceof Spanned
                && ((Spanned) rendered).getSpans(0, rendered.length(), URLSpan.class).length > 0) {
            tv.setLinksClickable(true);
            tv.setMovementMethod(LinkMovementMethod.getInstance());
        }
    }

    static String plain(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        return render(raw).toString().replaceAll("\\s+", " ").trim();
    }
}
