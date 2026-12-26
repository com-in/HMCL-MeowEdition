// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.value;

import org.glavo.meow.MeowContext;

import java.util.List;

public final class MeowBoolValue implements MeowFunction {
    public static final MeowBoolValue TRUE = new MeowBoolValue(true);
    public static final MeowBoolValue FALSE = new MeowBoolValue(false);

    private final boolean value;

    private MeowBoolValue(boolean value) {
        this.value = value;
    }

    public static MeowBoolValue of(boolean value) {
        return value ? TRUE : FALSE;
    }

    public static boolean isTruthy(MeowValue value) {
        if (value == null || value == MeowUnit.UNIT) {
            return false;
        }
        if (value instanceof MeowBoolValue boolValue) {
            return boolValue.value;
        }
        return true;
    }

    public boolean value() {
        return value;
    }

    @Override
    public String getName() {
        return value ? "true" : "false";
    }

    @Override
    public MeowValue applyValues(MeowContext context, List<MeowValue> args) {
        if (args.size() >= 2) {
            return value ? args.get(0) : args.get(1);
        }
        return this;
    }

    @Override
    public String toDisplayString(MeowContext context) {
        return Boolean.toString(value);
    }

    @Override
    public String toString() {
        return Boolean.toString(value);
    }
}
