package com.idm.fotaagent.enabler.ui.userinit;

/** Coordinates in the visible part of the window, measured in pixels. */
final class MenuBounds {
    final int x, y, width, height;

    MenuBounds(int availableWidth, int availableHeight, int tapX, int tapY,
               int preferredWidth, int preferredHeight, int gap) {
        width = Math.min(availableWidth, preferredWidth);
        height = Math.min(availableHeight, preferredHeight);
        x = clamp(tapX - width / 2, availableWidth - width);
        int below = availableHeight - tapY - gap;
        int above = tapY - gap;
        int top = height <= below || below >= above ? tapY + gap : tapY - gap - height;
        y = clamp(top, availableHeight - height);
    }

    private static int clamp(int value, int maximum) {
        return Math.max(0, Math.min(value, maximum));
    }
}
