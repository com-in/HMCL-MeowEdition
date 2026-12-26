// SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
// SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
package org.glavo.meow.value;

import org.glavo.meow.MeowContext;

import java.util.List;
import java.util.Objects;

public final class MeowObject implements MeowFunction {
    private final Object handle;
    private final String kind;

    public MeowObject(String kind, Object handle) {
        this.kind = kind;
        this.handle = handle;
    }

    public Object handle() {
        return handle;
    }

    public String kind() {
        return kind;
    }

    @SuppressWarnings("unchecked")
    public <T> T as(Class<T> type) {
        if (!type.isInstance(handle)) {
            throw new IllegalArgumentException("Expected " + type.getSimpleName() + ", got " + (handle == null ? "null" : handle.getClass().getSimpleName()));
        }
        return (T) handle;
    }

    @Override
    public String getName() {
        return kind + "@" + Integer.toHexString(System.identityHashCode(handle));
    }

    @Override
    public MeowValue applyValues(MeowContext context, List<MeowValue> args) {
        return this;
    }

    @Override
    public String toDisplayString(MeowContext context) {
        return "<" + kind + ":" + handle + ">";
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof MeowObject that && Objects.equals(this.handle, that.handle);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(handle);
    }
}
