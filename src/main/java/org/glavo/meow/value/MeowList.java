// SPDX-FileCopyrightText: Copyright (C) 2025 Glavo
// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
// Modified on 2026-12-18 for HMCL-Meow; see LICENSE.
package org.glavo.meow.value;

import org.glavo.meow.MeowContext;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public final class MeowList implements MeowFunction {
    private final List<MeowValue> values;

    public MeowList(List<MeowValue> values) {
        this.values = new ArrayList<>(values);
    }

    public MeowList() {
        this.values = new ArrayList<>();
    }

    public List<MeowValue> values() {
        return values;
    }

    @Override
    public String getName() {
        return "list@" + Integer.toHexString(System.identityHashCode(this));
    }

    @Override
    public MeowValue applyValues(MeowContext context, List<MeowValue> args) {
        if (args.size() == 1 && args.getFirst() instanceof MeowIntegerValue(long idx)) {
            int i = (int) idx;
            if (i < 0 || i >= values.size()) {
                return MeowUnit.UNIT;
            }
            return values.get(i);
        }
        return this;
    }

    @Override
    public String toDisplayString(MeowContext context) {
        return values.stream()
                .map(v -> v.toDisplayString(context))
                .collect(Collectors.joining(", ", "[", "]"));
    }

    @Override
    public String toString() {
        return values.toString();
    }
}
