/*
 * SPDX-FileCopyrightText: Copyright (C) 2025 Glavo
 * SPDX-FileCopyrightText: Copyright (C) 2026 HMCL-Meow Contributors
 * SPDX-License-Identifier: GPL-3.0-or-later WITH AdditionRef-HMCL
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Modified on 2026-12-18 for HMCL-Meow (Hello Minecraft! Launcher Meow Edition).
 * Subject to the Additional Terms for Hello Minecraft! Launcher; see LICENSE.
 */
package org.glavo.meow.value;

import org.glavo.meow.Meow;
import org.glavo.meow.MeowContext;
import org.glavo.meow.MeowUtils;
import org.glavo.meow.ast.MeowExpression;
import org.glavo.meow.ast.MeowExpressionList;
import org.glavo.meow.ast.MeowIdentifier;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHighlightColor;

import java.util.ArrayList;
import java.util.List;

public enum MeowBuiltinMacro implements MeowMacro {
    LET("let", 0x00B0F0) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            MeowUtils.checkArgsCount(args, 2);
            MeowExpression name = args.getFirst();
            if (!(name instanceof MeowIdentifier(Meow meow))) {
                throw new IllegalArgumentException("Expected identifier, but got " + name);
            }

            MeowValue value = args.get(1).eval(context);
            context.setValue(meow, value);
            return value;
        }
    },
    LAMBDA("lambda", 0x00B050) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            if (args.isEmpty()) {
                throw new IllegalArgumentException("Expected at least 2 arguments, but got 0: " + args);
            }

            List<Meow> parameters;
            if (args.getFirst() instanceof MeowIdentifier(Meow meow)) {
                parameters = List.of(meow);
            } else if (args.getFirst() instanceof MeowExpressionList(List<MeowExpression> nodes)) {
                parameters = nodes.stream().map(node -> {
                    if (!(node instanceof MeowIdentifier(Meow meow))) {
                        throw new IllegalArgumentException("Expected identifier, but got " + node);
                    }
                    return meow;
                }).toList();
            } else {
                throw new IllegalArgumentException("Expected parameter list, but got " + args.getFirst());
            }

            return new MeowLambda(context, parameters, args.subList(1, args.size()));
        }
    },
    INTEGER("integer", 0x000000) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            MeowUtils.checkArgsCount(args, 1);
            if (args.getFirst() instanceof MeowIdentifier(Meow meow)) {
                Double fontSize = meow.getFontSize();
                if (fontSize == null) {
                    throw new IllegalArgumentException("Font size not set");
                }
                return new MeowIntegerValue(fontSize.longValue());
            } else {
                throw new IllegalArgumentException("Expected an identifier, but got " + args.getFirst());
            }
        }
    },
    SET("set!", 0x00B0F1) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            MeowUtils.checkArgsCount(args, 2);
            if (!(args.getFirst() instanceof MeowIdentifier(Meow meow))) {
                throw new IllegalArgumentException("set! expects identifier, got " + args.getFirst());
            }
            MeowValue value = args.get(1).eval(context);
            context.assignValue(meow, value);
            return value;
        }
    },
    IF("if", 0x00B0F2) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            if (args.size() < 2 || args.size() > 3) {
                throw new IllegalArgumentException("if expects 2 or 3 arguments, got " + args.size());
            }
            if (MeowBoolValue.isTruthy(args.get(0).eval(context))) {
                return args.get(1).eval(context);
            } else if (args.size() == 3) {
                return args.get(2).eval(context);
            }
            return MeowUnit.UNIT;
        }
    },
    BEGIN("begin", 0x00B0F3) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            MeowValue result = MeowUnit.UNIT;
            for (MeowExpression expr : args) {
                result = expr.eval(context);
            }
            return result;
        }
    },
    WHILE("while", 0x00B0F4) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            if (args.isEmpty()) {
                throw new IllegalArgumentException("while expects at least 1 argument");
            }
            MeowExpression cond = args.getFirst();
            List<MeowExpression> body = args.subList(1, args.size());
            MeowValue last = MeowUnit.UNIT;
            while (MeowBoolValue.isTruthy(cond.eval(context))) {
                for (MeowExpression expr : body) {
                    last = expr.eval(context);
                }
            }
            return last;
        }
    },
    AND("and", 0x00B0F5) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            MeowValue last = MeowBoolValue.TRUE;
            for (MeowExpression expr : args) {
                last = expr.eval(context);
                if (!MeowBoolValue.isTruthy(last)) {
                    return MeowBoolValue.FALSE;
                }
            }
            return last;
        }
    },
    OR("or", 0x00B0F6) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            for (MeowExpression expr : args) {
                MeowValue val = expr.eval(context);
                if (MeowBoolValue.isTruthy(val)) {
                    return val;
                }
            }
            return MeowBoolValue.FALSE;
        }
    },
    TRY("try", 0x00B0F7) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            MeowUtils.checkArgsCount(args, 3);
            if (!(args.get(1) instanceof MeowIdentifier(Meow errVar))) {
                throw new IllegalArgumentException("try expects error identifier as 2nd arg");
            }
            try {
                return args.get(0).eval(context);
            } catch (Throwable t) {
                MeowContext catchCtx = new MeowContext(context);
                String msg = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
                catchCtx.setValue(errVar, MeowText.of(msg));
                return args.get(2).eval(catchCtx);
            }
        }
    },
    FOR_EACH("for-each", 0x00B0F8) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            if (args.size() < 3) {
                throw new IllegalArgumentException("for-each expects (for-each var list body...)");
            }
            if (!(args.get(0) instanceof MeowIdentifier(Meow itemVar))) {
                throw new IllegalArgumentException("for-each expects identifier as 1st arg");
            }
            MeowValue iterable = args.get(1).eval(context);
            List<MeowValue> items;
            if (iterable instanceof MeowList list) {
                items = new ArrayList<>(list.values());
            } else if (iterable instanceof MeowMap map) {
                synchronized (map.entries()) {
                    items = map.entries().keySet().stream().<MeowValue>map(MeowText::of).toList();
                }
            } else if (iterable == MeowUnit.UNIT) {
                return MeowUnit.UNIT;
            } else {
                throw new IllegalArgumentException("for-each expects list or map, got " + iterable.toDisplayString(context));
            }
            List<MeowExpression> body = args.subList(2, args.size());
            MeowValue last = MeowUnit.UNIT;
            for (MeowValue item : items) {
                MeowContext iterCtx = new MeowContext(context);
                iterCtx.setValue(itemVar, item);
                for (MeowExpression expr : body) {
                    last = expr.eval(iterCtx);
                }
            }
            return last;
        }
    },
    DEF("def", 0x00B0F9) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            if (args.size() < 2) {
                throw new IllegalArgumentException("def expects (def (name params...) body...)");
            }
            if (!(args.getFirst() instanceof MeowExpressionList(List<MeowExpression> sig)) || sig.isEmpty()) {
                throw new IllegalArgumentException("def expects non-empty signature list");
            }
            if (!(sig.getFirst() instanceof MeowIdentifier(Meow fnName))) {
                throw new IllegalArgumentException("def function name must be identifier");
            }
            List<Meow> params = new ArrayList<>();
            for (int i = 1; i < sig.size(); i++) {
                if (!(sig.get(i) instanceof MeowIdentifier(Meow param))) {
                    throw new IllegalArgumentException("def parameter must be identifier");
                }
                params.add(param);
            }
            MeowLambda lambda = new MeowLambda(context, params, args.subList(1, args.size()));
            context.setValue(fnName, lambda);
            return lambda;
        }
    },
    COND("cond", 0x00B0FA) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            for (MeowExpression clauseExpr : args) {
                if (!(clauseExpr instanceof MeowExpressionList(List<MeowExpression> clause)) || clause.isEmpty()) {
                    throw new IllegalArgumentException("cond expects list clauses");
                }
                if (MeowBoolValue.isTruthy(clause.getFirst().eval(context))) {
                    MeowValue res = MeowUnit.UNIT;
                    for (int i = 1; i < clause.size(); i++) {
                        res = clause.get(i).eval(context);
                    }
                    return res;
                }
            }
            return MeowUnit.UNIT;
        }
    },
    WHEN("when", 0x00B0FB) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            if (args.isEmpty()) {
                throw new IllegalArgumentException("when expects at least 1 argument");
            }
            if (!MeowBoolValue.isTruthy(args.getFirst().eval(context))) {
                return MeowUnit.UNIT;
            }
            MeowValue res = MeowUnit.UNIT;
            for (int i = 1; i < args.size(); i++) {
                res = args.get(i).eval(context);
            }
            return res;
        }
    },
    LET_STAR("let*", 0x00B0FC) {
        @Override
        public MeowValue process(MeowContext context, List<MeowExpression> args) {
            if (args.size() < 2) {
                throw new IllegalArgumentException("let* expects (let* ((k v)...) body...)");
            }
            if (!(args.getFirst() instanceof MeowExpressionList(List<MeowExpression> bindings))) {
                throw new IllegalArgumentException("let* expects binding list");
            }
            MeowContext local = new MeowContext(context);
            for (MeowExpression b : bindings) {
                if (!(b instanceof MeowExpressionList(List<MeowExpression> pair)) || pair.size() != 2) {
                    throw new IllegalArgumentException("let* binding must be (ident value)");
                }
                if (!(pair.get(0) instanceof MeowIdentifier(Meow ident))) {
                    throw new IllegalArgumentException("let* binding name must be identifier");
                }
                local.setValue(ident, pair.get(1).eval(local));
            }
            MeowValue res = MeowUnit.UNIT;
            for (int i = 1; i < args.size(); i++) {
                res = args.get(i).eval(local);
            }
            return res;
        }
    };

    private final String name;
    private final Meow meow;

    MeowBuiltinMacro(String name, int color) {
        this.name = name;
        this.meow = Meow.builtin(color, STHighlightColor.LIGHT_GRAY);
    }

    @Override
    public String getName() {
        return name;
    }

    public Meow getMeow() {
        return meow;
    }

    @Override
    public abstract MeowValue process(MeowContext context, List<MeowExpression> args);
}
