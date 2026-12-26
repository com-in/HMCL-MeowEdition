// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.stdlib;

import org.glavo.meow.Meow;
import org.glavo.meow.MeowContext;
import org.glavo.meow.value.MeowBuiltinFunction;
import org.glavo.meow.value.MeowBuiltinMacro;
import org.glavo.meow.value.MeowFunction;
import org.glavo.meow.value.MeowValue;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHighlightColor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MeowStdlibRegistry {
    public record Entry(String name, Meow meow, MeowValue value) {}

    private static final Map<String, Entry> BY_NAME = new LinkedHashMap<>();
    private static final Map<Meow, Entry> BY_MEOW = new LinkedHashMap<>();

    static {
        for (MeowBuiltinMacro macro : MeowBuiltinMacro.values()) {
            register(macro.getName(), macro.getMeow(), macro);
        }
        for (MeowBuiltinFunction fn : MeowBuiltinFunction.values()) {
            register(fn.getName(), fn.getMeow(), fn);
        }
        CoreStdlib.registerAll();
        IoStdlib.registerAll();
        BinaryStdlib.registerAll();
        GuiStdlib.registerAll();
        FxStdlib.registerAll();
    }

    public static void registerFn(String name, int color, MeowFunction impl) {
        Meow meow = Meow.builtin(color, STHighlightColor.YELLOW);
        MeowFunction named = new MeowFunction() {
            @Override
            public String getName() {
                return name;
            }

            @Override
            public MeowValue applyValues(MeowContext context, List<MeowValue> args) {
                return impl.applyValues(context, args);
            }
        };
        register(name, meow, named);
    }

    public static void registerValue(String name, int color, MeowValue value) {
        Meow meow = Meow.builtin(color, STHighlightColor.YELLOW);
        register(name, meow, value);
    }

    private static void register(String name, Meow meow, MeowValue value) {
        if (BY_NAME.containsKey(name)) {
            throw new IllegalStateException("Duplicate builtin name: " + name);
        }
        if (BY_MEOW.containsKey(meow)) {
            throw new IllegalStateException("Duplicate builtin Meow style for " + name + " and " + BY_MEOW.get(meow).name());
        }
        Entry entry = new Entry(name, meow, value);
        BY_NAME.put(name, entry);
        BY_MEOW.put(meow, entry);
    }

    public static Entry getByName(String name) {
        return BY_NAME.get(name);
    }

    public static Entry getByMeow(Meow meow) {
        return BY_MEOW.get(meow);
    }

    public static Map<String, Entry> allByName() {
        return Collections.unmodifiableMap(BY_NAME);
    }

    private MeowStdlibRegistry() {}
}
