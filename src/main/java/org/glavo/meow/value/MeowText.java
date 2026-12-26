// SPDX-FileCopyrightText: Copyright (C) 2025 Glavo
// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
// Modified on 2026-12-18 for HMCL-Meow; see LICENSE.
package org.glavo.meow.value;

import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.glavo.meow.MeowContext;
import org.glavo.meow.MeowUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MeowText implements MeowFunction {
    private final List<XWPFRun> content;
    private final String plainText;

    public MeowText(List<XWPFRun> content) {
        this.content = content;
        StringBuilder sb = new StringBuilder();
        for (XWPFRun run : content) {
            String t = run.text();
            if (t != null) {
                sb.append(t);
            }
        }
        this.plainText = sb.toString();
    }

    private MeowText(String plainText) {
        this.content = null;
        this.plainText = plainText == null ? "" : plainText;
    }

    public static MeowText of(String text) {
        return new MeowText(text);
    }

    public boolean isRichText() {
        return content != null;
    }

    public List<XWPFRun> content() {
        if (content != null) {
            return content;
        }
        return List.of(MeowUtils.toXWPFRun(plainText));
    }

    public String text() {
        return plainText;
    }

    @Override
    public String getName() {
        return "text@" + Integer.toHexString(System.identityHashCode(this));
    }

    @Override
    public MeowValue applyValues(MeowContext context, List<MeowValue> args) {
        if (args.isEmpty()) {
            return this;
        }
        boolean hasRich = this.content != null;
        if (!hasRich) {
            for (MeowValue arg : args) {
                if (arg instanceof MeowText t && t.isRichText()) {
                    hasRich = true;
                    break;
                }
            }
        }
        if (hasRich) {
            List<XWPFRun> results = new ArrayList<>(this.content());
            for (MeowValue arg : args) {
                if (arg instanceof MeowText t) {
                    results.addAll(t.content());
                } else {
                    results.add(MeowUtils.toXWPFRun(arg.toDisplayString(context)));
                }
            }
            return new MeowText(results);
        }
        StringBuilder sb = new StringBuilder(this.plainText);
        for (MeowValue arg : args) {
            sb.append(arg.toDisplayString(context));
        }
        return MeowText.of(sb.toString());
    }

    @Override
    public String toDebugString(MeowContext context) {
        if (content != null) {
            return MeowUtils.toDebugString(content);
        }
        return "\"" + plainText.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }

    @Override
    public String toDisplayString(MeowContext context) {
        return plainText;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof MeowText other && Objects.equals(this.plainText, other.plainText);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(plainText);
    }

    @Override
    public String toString() {
        return plainText;
    }
}
