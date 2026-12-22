package com.idm.fotaagent.enabler.ui.userinit;

final class ChatMessage {
    // BugReportRelay.value counts UTF-16 units, including our attachment notice.
    private static final int LIMIT = 1300;

    static String caption(String fileName) {
        return fileName == null ? "" : "📎 " + fileName;
    }

    static String preview(String text, String fileName) {
        String prefix = fileName == null ? "" : caption(fileName) + "\n";
        if (prefix.length() + text.length() <= LIMIT) return prefix + text;
        prefix += "[전체 메시지 / Full text: logs.zip → message.txt]\n";
        int end = LIMIT - prefix.length() - 1;
        if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
        return prefix + text.substring(0, end) + "…";
    }

    static boolean needsFile(String text, String fileName) {
        return text.length() + (fileName == null ? 0 : caption(fileName).length() + 1) > LIMIT;
    }
}
