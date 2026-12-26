// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.value;

import org.glavo.meow.MeowContext;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class MeowMap implements MeowFunction {
    private final Map<String, MeowValue> entries;

    public MeowMap() {
        this.entries = Collections.synchronizedMap(new LinkedHashMap<>());
    }

    public MeowMap(Map<String, MeowValue> initial) {
        this.entries = Collections.synchronizedMap(new LinkedHashMap<>(initial));
    }

    public Map<String, MeowValue> entries() {
        return entries;
    }

    @Override
    public String getName() {
        return "map@" + Integer.toHexString(System.identityHashCode(this));
    }

    @Override
    public MeowValue applyValues(MeowContext context, List<MeowValue> args) {
        if (args.size() == 1) {
            String key = args.getFirst().toDisplayString(context);
            return entries.getOrDefault(key, MeowUnit.UNIT);
        }
        if (args.size() == 2) {
            String key = args.get(0).toDisplayString(context);
            return entries.getOrDefault(key, args.get(1));
        }
        return this;
    }

    @Override
    public String toDisplayString(MeowContext context) {
        synchronized (entries) {
            return entries.entrySet().stream()
                    .map(e -> e.getKey() + ": " + e.getValue().toDisplayString(context))
                    .collect(Collectors.joining(", ", "{", "}"));
        }
    }

    @Override
    public String toString() {
        return entries.toString();
    }
}
