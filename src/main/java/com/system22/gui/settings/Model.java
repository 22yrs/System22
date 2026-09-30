package com.system22.gui.settings;

import com.system22.data.Settings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjDoubleConsumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

public final class Model {

    private Model() {}

    public static final Settings DEFAULTS = new Settings();

    private static final java.util.Set<String> SMALL = java.util.Set.of(
            "a", "an", "and", "the", "or", "nor", "but", "of", "to", "in", "on", "at", "by", "for", "from", "with", "as", "per", "vs");

    public static String title(String s) {
        if (s == null || s.isEmpty()) return s;
        String[] w = s.split(" ");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            String x = w[i];
            if (i > 0) out.append(' ');
            if (x.isEmpty()) continue;
            boolean small = i > 0 && i < w.length - 1 && SMALL.contains(x.toLowerCase(java.util.Locale.ROOT));
            out.append(small ? x.toLowerCase(java.util.Locale.ROOT) : Character.toUpperCase(x.charAt(0)) + x.substring(1));
        }
        return out.toString();
    }

    public record Category(String name, String icon, int accent, List<Group> groups) {
        public Category { name = Model.title(name); }

        public List<Feature> features() {
            List<Feature> out = new ArrayList<>();
            for (Group g : groups) out.addAll(g.features());
            return out;
        }
    }

    public record Group(String title, List<Feature> features) {
        public Group { title = Model.title(title); }
    }

    public static final class Feature {
        public final String name, desc;
        public Toggle master;
        public String actionLabel, icon;
        public Runnable action;
        public final List<Section> sections = new ArrayList<>();

        public Feature(String name, String desc) { this.name = title(name); this.desc = desc; }

        public boolean hasPage() { return !sections.isEmpty(); }

        public boolean on(Settings s) { return master != null && master.get.apply(s); }
    }

    public record Section(String title, List<Opt> opts) {
        public Section { title = Model.title(title); }
    }

    public abstract static class Opt {
        public final String label;
        public Predicate<Settings> visible = s -> true;
        public boolean resettable = true;

        protected Opt(String label) { this.label = title(label); }

        @SuppressWarnings("unchecked")
        public <T extends Opt> T when(Predicate<Settings> p) { visible = p; return (T) this; }

        @SuppressWarnings("unchecked")
        public <T extends Opt> T noReset() { resettable = false; return (T) this; }

        public void reset(Settings s) {}
    }

    public static final class Toggle extends Opt {
        public final Function<Settings, Boolean> get;
        public final BiConsumer<Settings, Boolean> set;

        public Toggle(String label, Function<Settings, Boolean> get, BiConsumer<Settings, Boolean> set) {
            super(label); this.get = get; this.set = set;
        }

        @Override public void reset(Settings s) { set.accept(s, get.apply(DEFAULTS)); }
    }

    public static final class Choice extends Opt {
        public final Supplier<List<String>> options;
        public final ToIntFunction<Settings> get;
        public final ObjIntConsumer<Settings> set;

        public Choice(String label, Supplier<List<String>> options, ToIntFunction<Settings> get, ObjIntConsumer<Settings> set) {
            super(label); this.options = options; this.get = get; this.set = set;
        }

        @Override public void reset(Settings s) { set.accept(s, get.applyAsInt(DEFAULTS)); }
    }

    public static final class Num extends Opt {
        public final double min, max, step;
        public final ToDoubleFunction<Settings> get;
        public final ObjDoubleConsumer<Settings> set;
        public final Function<Double, String> fmt;

        public Num(String label, double min, double max, double step, ToDoubleFunction<Settings> get,
                   ObjDoubleConsumer<Settings> set, Function<Double, String> fmt) {
            super(label); this.min = min; this.max = max; this.step = step; this.get = get; this.set = set; this.fmt = fmt;
        }

        public double snap(double v) {
            double c = Math.max(min, Math.min(max, v));
            double k = Math.round((c - min) / step);
            return Math.max(min, Math.min(max, min + k * step));
        }

        @Override public void reset(Settings s) { set.accept(s, get.applyAsDouble(DEFAULTS)); }
    }

    public static final class Color extends Opt {
        public final ToIntFunction<Settings> get;
        public final ObjIntConsumer<Settings> set;
        public final boolean alpha;

        public Color(String label, ToIntFunction<Settings> get, ObjIntConsumer<Settings> set, boolean alpha) {
            super(label); this.get = get; this.set = set; this.alpha = alpha;
        }

        @Override public void reset(Settings s) { set.accept(s, get.applyAsInt(DEFAULTS)); }
    }

    public static final class Text extends Opt {
        public final Function<Settings, String> get;
        public final BiConsumer<Settings, String> set;
        public final int max;
        public String hint = "";
        public boolean area;
        public boolean newlines;
        public boolean sound;
        public Predicate<String> valid;

        public Text(String label, Function<Settings, String> get, BiConsumer<Settings, String> set, int max) {
            super(label); this.get = get; this.set = set; this.max = max;
        }

        public Text hint(String h) { hint = h; return this; }
        public Text area() { area = true; return this; }
        public Text newlines() { area = true; newlines = true; return this; }
        public Text sound() { sound = true; return this; }
        public Text valid(Predicate<String> p) { valid = p; return this; }

        public boolean live() { return valid == null && !sound; }

        @Override public void reset(Settings s) { set.accept(s, get.apply(DEFAULTS)); }
    }

    public static final class Button extends Opt {
        public final Supplier<String> text;
        public final Runnable run;

        public Button(String label, Supplier<String> text, Runnable run) {
            super(label); this.text = () -> title(text.get()); this.run = run; this.resettable = false;
        }
    }

    public static final class Info extends Opt {
        public final Supplier<String> text;
        public final Predicate<Settings> warn;

        public Info(Supplier<String> text, Predicate<Settings> warn) {
            super(""); this.text = text; this.warn = warn; this.resettable = false;
        }
    }

    public static final class Dual extends Opt {
        public final String colA, colB;
        public final Function<Settings, Boolean> getA, getB;
        public final BiConsumer<Settings, Boolean> setA, setB;
        public String note;

        public Dual note(String n) { note = n; return this; }

        public Dual(String label, String colA, String colB,
                    Function<Settings, Boolean> getA, BiConsumer<Settings, Boolean> setA,
                    Function<Settings, Boolean> getB, BiConsumer<Settings, Boolean> setB) {
            super(label); this.colA = title(colA); this.colB = title(colB); this.getA = getA; this.setA = setA; this.getB = getB; this.setB = setB;
        }

        @Override public void reset(Settings s) {
            setA.accept(s, getA.apply(DEFAULTS));
            if (setB != null) setB.accept(s, getB.apply(DEFAULTS));
        }
    }

    public static final class Key extends Opt {
        public final ToIntFunction<Settings> get;
        public final ObjIntConsumer<Settings> set;

        public Key(String label, ToIntFunction<Settings> get, ObjIntConsumer<Settings> set) {
            super(label); this.get = get; this.set = set;
        }

        @Override public void reset(Settings s) { set.accept(s, get.applyAsInt(DEFAULTS)); }
    }

    public static final class Custom extends Opt {
        public final String kind;

        public Custom(String kind) { super(""); this.kind = kind; this.resettable = false; }
    }
}
