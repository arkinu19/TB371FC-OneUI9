package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Browser;
import android.text.Layout;
import android.text.Selection;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.ArrowKeyMovementMethod;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Shared safe hyperlink renderer and click handler for all OTA TextViews:
 * release notes (official/test/kernel), notices, tables, lists, headers,
 * pre/post-install guidance, and bug-report chat bubbles.
 */
public final class OtaLinks {
    private OtaLinks() {}

    static int defaultColor(Context context) {
        return OtaSurface.accent(OtaSurface.night(context));
    }

    static void apply(TextView view, CharSequence text) {
        if (view == null) return;
        apply(view, text, defaultColor(view.getContext()));
    }

    /**
     * Applies safe clickable hyperlinks to a TextView while preserving existing spans,
     * link text color, and text selection/copy behavior.
     *
     * @param view      target TextView
     * @param text      plain text or pre-formatted Spanned text
     * @param linkColor link text color (0 falls back to theme accent color)
     */
    public static void apply(TextView view, CharSequence text, int linkColor) {
        if (view == null) return;
        CharSequence formatted = prepare(text);
        int resolvedColor = linkColor != 0 ? linkColor : defaultColor(view.getContext());
        view.setText(formatted);
        view.setLinkTextColor(resolvedColor);

        boolean hasLinks = formatted instanceof Spanned
                && ((Spanned) formatted).getSpans(0, formatted.length(), SafeUrlSpan.class).length > 0;
        if (hasLinks) {
            view.setLinksClickable(true);
            if (view.isTextSelectable()) {
                view.setMovementMethod(SelectableLinkMovementMethod.shared());
            } else {
                view.setMovementMethod(ClickableLinkMovementMethod.shared());
            }
        } else if (!view.isTextSelectable()
                && view.getMovementMethod() instanceof ClickableLinkMovementMethod) {
            view.setMovementMethod(null);
        }
    }

    static CharSequence prepare(CharSequence text) {
        if (text == null || text.length() == 0) return "";
        if (text instanceof Spanned) {
            return linkifySpanned((Spanned) text);
        }
        WebLinkParser.ParsedText parsed = WebLinkParser.parsePlainText(text.toString(), true);
        if (parsed.links.isEmpty()) {
            return parsed.text;
        }
        SpannableStringBuilder ssb = new SpannableStringBuilder(parsed.text);
        for (WebLinkParser.Span span : parsed.links) {
            ssb.setSpan(new SafeUrlSpan(span.url), span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return ssb;
    }

    private static CharSequence linkifySpanned(Spanned source) {
        SpannableStringBuilder ssb = new SpannableStringBuilder(source);
        List<int[]> excluded = new ArrayList<>();

        // 1. Protect monospace code spans and Markdown images from bare URL detection
        TypefaceSpan[] typefaces = ssb.getSpans(0, ssb.length(), TypefaceSpan.class);
        for (TypefaceSpan tf : typefaces) {
            if ("monospace".equalsIgnoreCase(tf.getFamily())) {
                int s = ssb.getSpanStart(tf);
                int e = ssb.getSpanEnd(tf);
                if (s >= 0 && e > s) excluded.add(new int[]{s, e});
            }
        }
        String plain = ssb.toString();
        for (int i = 0; i + 1 < plain.length(); i++) {
            if (plain.charAt(i) == '!' && plain.charAt(i + 1) == '[') {
                int imgEnd = WebLinkParser.matchMarkdownImageEnd(plain, i);
                if (imgEnd > i) {
                    excluded.add(new int[]{i, imgEnd});
                    i = imgEnd - 1;
                }
            }
        }

        // 2. Sanitize and wrap existing URLSpans with SafeUrlSpan (and exclude from bare scan)
        URLSpan[] existing = ssb.getSpans(0, ssb.length(), URLSpan.class);
        for (URLSpan span : existing) {
            int s = ssb.getSpanStart(span);
            int e = ssb.getSpanEnd(span);
            int flags = ssb.getSpanFlags(span);
            ssb.removeSpan(span);
            if (s < 0 || e <= s) continue;
            if (overlapsAny(excluded, s, e)) continue;
            String safe = WebLinkParser.normalizeUrl(span.getURL(), true);
            if (safe != null) {
                ssb.setSpan(new SafeUrlSpan(safe), s, e, flags);
                excluded.add(new int[]{s, e});
            }
        }

        // 3. Find bare links only outside code and existing link spans
        List<int[]> merged = mergeRanges(excluded);
        int cursor = 0;
        int len = ssb.length();
        for (int[] range : merged) {
            if (range[0] > cursor) {
                applyBareLinks(ssb, cursor, range[0]);
            }
            if (range[1] > cursor) {
                cursor = range[1];
            }
        }
        if (cursor < len) {
            applyBareLinks(ssb, cursor, len);
        }
        return ssb;
    }

    private static void applyBareLinks(SpannableStringBuilder ssb, int start, int end) {
        List<WebLinkParser.Span> bare = WebLinkParser.findBareLinks(ssb, start, end, true);
        for (WebLinkParser.Span sp : bare) {
            ssb.setSpan(new SafeUrlSpan(sp.url), sp.start, sp.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static boolean overlapsAny(List<int[]> ranges, int s, int e) {
        for (int[] r : ranges) {
            if (s < r[1] && e > r[0]) return true;
        }
        return false;
    }

    private static List<int[]> mergeRanges(List<int[]> ranges) {
        if (ranges.size() <= 1) return ranges;
        ranges.sort(Comparator.comparingInt(a -> a[0]));
        List<int[]> out = new ArrayList<>(ranges.size());
        int[] cur = new int[]{ranges.get(0)[0], ranges.get(0)[1]};
        for (int i = 1; i < ranges.size(); i++) {
            int[] next = ranges.get(i);
            if (next[0] <= cur[1]) {
                if (next[1] > cur[1]) cur[1] = next[1];
            } else {
                out.add(cur);
                cur = new int[]{next[0], next[1]};
            }
        }
        out.add(cur);
        return out;
    }

    static final class SafeUrlSpan extends URLSpan {
        SafeUrlSpan(String url) {
            super(url);
        }

        @Override
        public void onClick(View widget) {
            if (widget == null) return;
            String safe = WebLinkParser.normalizeUrl(getURL(), true);
            if (safe == null) return;
            Context ctx = widget.getContext();
            if (ctx == null) return;
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(safe));
                if (!safe.startsWith("mailto:")) {
                    intent.addCategory(Intent.CATEGORY_BROWSABLE);
                }
                intent.putExtra(Browser.EXTRA_APPLICATION_ID, ctx.getPackageName());
                if (!(ctx instanceof Activity)) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                }
                ctx.startActivity(intent);
            } catch (ActivityNotFoundException | SecurityException e) {
                showNoAppToast(ctx);
            }
        }
    }

    private static void showNoAppToast(Context ctx) {
        try {
            Locale loc = ctx.getResources().getConfiguration().getLocales().get(0);
            String msg = QaLocale.text(loc,
                    "링크를 열 수 있는 앱이 없습니다.",
                    "No app available to open this link.",
                    "このリンクを開けるアプリがありません。",
                    "没有可打开此链接的应用。",
                    "沒有可開啟此連結的應用程式。",
                    "Không có ứng dụng nào để mở liên kết này.",
                    "Нет приложения для открытия этой ссылки.");
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    private static ClickableSpan findLinkAt(TextView widget, Spannable buffer, MotionEvent event) {
        Layout layout = widget.getLayout();
        if (layout == null) return null;
        int x = (int) event.getX() - widget.getTotalPaddingLeft() + widget.getScrollX();
        int y = (int) event.getY() - widget.getTotalPaddingTop() + widget.getScrollY();
        if (y < 0 || y >= layout.getHeight()) return null;
        int line = layout.getLineForVertical(y);
        if (x < layout.getLineLeft(line) || x > layout.getLineRight(line)) return null;
        int off = layout.getOffsetForHorizontal(line, x);
        ClickableSpan[] spans = buffer.getSpans(off, off, ClickableSpan.class);
        return spans.length > 0 ? spans[0] : null;
    }

    /**
     * Preserves Android text selection/copy (ArrowKeyMovementMethod) while handling
     * clean single-tap clicks on links.
     */
    private static final class SelectableLinkMovementMethod extends ArrowKeyMovementMethod {
        private static SelectableLinkMovementMethod instance;
        private float downX;
        private float downY;
        private long downTime;

        static SelectableLinkMovementMethod shared() {
            if (instance == null) instance = new SelectableLinkMovementMethod();
            return instance;
        }

        @Override
        public boolean onTouchEvent(TextView widget, Spannable buffer, MotionEvent event) {
            int action = event.getAction();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = event.getX();
                downY = event.getY();
                downTime = event.getEventTime();
            } else if (action == MotionEvent.ACTION_UP) {
                int slop = ViewConfiguration.get(widget.getContext()).getScaledTouchSlop();
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                long elapsed = event.getEventTime() - downTime;
                boolean isTap = (dx * dx + dy * dy) <= (float) (slop * slop)
                        && elapsed < ViewConfiguration.getLongPressTimeout();
                if (isTap && !widget.hasSelection()) {
                    ClickableSpan link = findLinkAt(widget, buffer, event);
                    if (link != null) {
                        Selection.removeSelection(buffer);
                        link.onClick(widget);
                        return true;
                    }
                }
            }
            return super.onTouchEvent(widget, buffer, event);
        }
    }

    /**
     * Click-only link movement method for non-selectable TextViews. Ignores taps outside
     * actual link text bounds so parent containers remain clickable.
     */
    private static final class ClickableLinkMovementMethod extends LinkMovementMethod {
        private static ClickableLinkMovementMethod instance;

        static ClickableLinkMovementMethod shared() {
            if (instance == null) instance = new ClickableLinkMovementMethod();
            return instance;
        }

        @Override
        public boolean onTouchEvent(TextView widget, Spannable buffer, MotionEvent event) {
            int action = event.getAction();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_DOWN) {
                ClickableSpan link = findLinkAt(widget, buffer, event);
                if (link != null) {
                    if (action == MotionEvent.ACTION_UP) {
                        link.onClick(widget);
                    }
                    return true;
                }
                Selection.removeSelection(buffer);
                return false;
            }
            return super.onTouchEvent(widget, buffer, event);
        }
    }
}
