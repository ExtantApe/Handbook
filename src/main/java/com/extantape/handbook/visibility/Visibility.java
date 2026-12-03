package com.extantape.handbook.visibility;

import com.extantape.handbook.config.HandbookConfig;
import com.extantape.handbook.config.Rule;
import com.extantape.handbook.facts.FactNames;
import com.extantape.handbook.page.Needs;
import com.extantape.handbook.page.Page;
import com.extantape.handbook.page.Section;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.regex.Matcher;

/**
 * The one place that decides who sees what. There's no show-by-default path: every check has to pass, and anything
 * that throws hides what was being checked. The order is fixed, and the first no wins: the admin locks, then what
 * the page needs, then the server's rules, then the page's own permission, then live facts.
 */
public final class Visibility {
    /** Declared {@code default: false}. Nothing in config can replace it. */
    public static final String ADMIN = "handbook.admin";
    /** Anyone holding this never sees an admin page. Checked in code before any rule, and nothing turns it off. */
    public static final String NEVER_ADMIN = "handbook.never-admin";

    /** A section that passed, with its facts filled in. */
    public record ShownSection(String id, List<String> lines) {}

    /** What the decision was for a page and each of its sections. Sections are empty unless the page is shown. */
    public record Result(Page page, Decision decision, List<ShownSection> sections,
                         Map<String, Decision> sectionDecisions) {
        public boolean shown() {
            return decision.shown();
        }
    }

    private final HandbookConfig config;
    private final BiConsumer<String, Throwable> failures;

    public Visibility(HandbookConfig config, BiConsumer<String, Throwable> failures) {
        this.config = config;
        this.failures = failures;
    }

    /** @param itemOnly leave out anything that would go stale in a book that's kept. */
    public Result decide(Page page, Viewer viewer, Environment env, boolean itemOnly) {
        Decision decision = guard(page.id(), () -> page(page, viewer, env, itemOnly));
        if (!decision.shown()) return new Result(page, decision, List.of(), Map.of());
        List<ShownSection> shown = new ArrayList<>();
        Map<String, Decision> each = new LinkedHashMap<>();
        for (Section section : page.sections()) {
            String key = page.id() + "/" + section.id();
            List<String> lines = new ArrayList<>();
            Decision d = guard(key, () -> section(key, section, viewer, env, itemOnly, lines));
            each.put(section.id(), d);
            if (d.shown()) shown.add(new ShownSection(section.id(), List.copyOf(lines)));
        }
        if (shown.isEmpty() && !page.id().equals(Page.CONTENTS)) {
            return new Result(page, Decision.hide("no section of it can be shown"), List.of(), each);
        }
        return new Result(page, decision, List.copyOf(shown), each);
    }

    private Decision guard(String key, Supplier<Decision> check) {
        try {
            return check.get();
        } catch (VirtualMachineError e) {
            throw e;
        } catch (Throwable e) {
            failures.accept(key, e);
            return Decision.hide("a check failed (" + e.getClass().getSimpleName() + ")");
        }
    }

    /**
     * The block that keeps someone off admin pages whatever they've been granted: null if this viewer isn't under
     * it, otherwise why. A config that can't be read counts as blocked, because the blocked groups are unknown.
     */
    public String neverAdmin(Viewer viewer) {
        if (config.broken() != null) return "config.yml can't be read";
        if (config.adminBroken() != null) return "the never-admin settings can't be read";
        if (viewer.has(NEVER_ADMIN)) return "never-admin permission";
        // An extra permission from config adds to the one above. It never takes its place.
        String extra = config.neverAdminPermission();
        if (extra != null && viewer.has(extra)) return "never-admin permission " + extra;
        for (String group : config.neverAdminGroups()) {
            if (viewer.inGroup(group)) return "never-admin group " + group;
        }
        return null;
    }

    /**
     * The admin locks alone: null if this viewer passes them, otherwise why not. They come first and read nothing a
     * rule could change.
     */
    public String adminLock(Viewer viewer) {
        String blocked = neverAdmin(viewer);
        if (blocked != null) return blocked;
        if (!viewer.has(ADMIN)) return "no " + ADMIN + " permission";
        return null;
    }

    private Decision page(Page page, Viewer viewer, Environment env, boolean itemOnly) {
        if (config.broken() != null) return Decision.hide("config.yml can't be read");
        if (page.admin()) {
            String locked = adminLock(viewer);
            if (locked != null) return Decision.hide(locked);
        }
        String missing = missing(page.needs(), env);
        if (missing != null) return Decision.hide(missing);
        String refused = refusal(page, config);
        if (refused != null) return Decision.hide(refused);
        if (config.badRules().containsKey(page.id())) return Decision.hide("its rule can't be read");
        Rule rule = config.rules().get(page.id());
        if (rule != null) {
            String no = ruleSaysNo(rule, viewer, env);
            if (no != null) return Decision.hide(no);
        }
        // A rule's permission takes the place of the page's own. On admin pages a different one was refused above,
        // so the page's own always still applies there.
        boolean replaced = !page.admin() && rule != null && rule.permission() != null;
        if (!replaced && page.permission() != null && !viewer.has(page.permission())) {
            return Decision.hide("no " + page.permission() + " permission");
        }
        String fact = factSaysNo(page.when(), page.unless(), env, itemOnly);
        if (fact != null) return Decision.hide(fact);
        if (replaced && page.permission() != null && !rule.permission().equals(page.permission())) {
            return Decision.show("config rule (its permission replaces " + page.permission() + ")");
        }
        return Decision.show(rule == null ? "default" : "config rule");
    }

    private Decision section(String key, Section section, Viewer viewer, Environment env, boolean itemOnly,
                             List<String> out) {
        if (section.bookOnly() && !itemOnly) return Decision.hide("it's for the kept book only");
        if (section.commandList() && itemOnly) return Decision.hide("the command list would go out of date in a kept book");
        String missing = missing(section.needs(), env);
        if (missing != null) return Decision.hide(missing);
        if (config.badRules().containsKey(key)) return Decision.hide("its rule can't be read");
        Rule rule = config.rules().get(key);
        if (rule != null) {
            String no = ruleSaysNo(rule, viewer, env);
            if (no != null) return Decision.hide(no);
        }
        String fact = factSaysNo(section.when(), section.unless(), env, itemOnly);
        if (fact != null) return Decision.hide(fact);
        for (String line : section.lines()) {
            Matcher m = FactNames.PLACEHOLDER.matcher(line);
            StringBuilder filled = new StringBuilder();
            while (m.find()) {
                String name = m.group(1);
                if (itemOnly && FactNames.changesOften(name)) {
                    return Decision.hide("{" + name + "} would go out of date in a kept book");
                }
                if (!(env.fact(name) instanceof String value) || value.isBlank()) {
                    return Decision.hide("{" + name + "} can't be read");
                }
                m.appendReplacement(filled, Matcher.quoteReplacement(value));
            }
            m.appendTail(filled);
            out.add(filled.toString());
        }
        if (section.commandList()) {
            // Added after the facts are filled in, so a command's description can never pull in a fact.
            List<String> listed = MoreCommands.lines(env.commands(), config.skipCommands());
            if (listed.isEmpty()) return Decision.hide("no other commands every player may use");
            out.addAll(listed);
            return Decision.show((rule == null ? "default" : "config rule") + ", " + listed.size()
                    + (listed.size() == 1 ? " command" : " commands"));
        }
        return Decision.show(rule == null ? "default" : "config rule");
    }

    /**
     * Why a rule on an admin page, or on one of its sections, hides the whole page, or null. A rule that would widen
     * it, or can't be read and so might, keeps the page hidden until the config is fixed.
     */
    public static String refusal(Page page, HandbookConfig config) {
        if (!page.admin()) return null;
        List<String> keys = new ArrayList<>();
        keys.add(page.id());
        config.rules().keySet().stream().filter(k -> k.startsWith(page.id() + "/")).sorted().forEach(keys::add);
        config.badRules().keySet().stream().filter(k -> k.startsWith(page.id() + "/")).sorted().forEach(keys::add);
        for (String key : keys) {
            if (config.badRules().containsKey(key)) return "refused: the rule for " + key + " can't be read";
            Rule rule = config.rules().get(key);
            if (rule == null) continue;
            String why = rule.widensAdmin(ADMIN, page.permission());
            if (why != null) return "refused: the rule for " + key + " would widen an admin page (" + why + ")";
        }
        return null;
    }

    public static String missing(Needs needs, Environment env) {
        for (String plugin : needs.plugins()) {
            if (!env.pluginEnabled(plugin)) return "plugin " + plugin + " isn't on";
        }
        for (String command : needs.commands()) {
            if (!env.commandPresent(command)) return "there's no /" + command + " command";
        }
        return null;
    }

    private static String ruleSaysNo(Rule rule, Viewer viewer, Environment env) {
        if (Boolean.FALSE.equals(rule.enabled())) return "switched off in config";
        if (rule.plugins() != null) {
            for (String plugin : rule.plugins()) {
                if (!env.pluginEnabled(plugin)) return "plugin " + plugin + " isn't on (config rule)";
            }
        }
        if (rule.worlds() != null && !rule.worlds().contains(viewer.world())) return "not in a world its rule lists";
        if (rule.hideInWorlds() != null
                && rule.hideInWorlds().stream().anyMatch(w -> w.equalsIgnoreCase(viewer.world()))) {
            return "hidden in this world by config";
        }
        if (rule.permission() != null && !rule.permission().isEmpty() && !viewer.has(rule.permission())) {
            return "no " + rule.permission() + " permission (config rule)";
        }
        if (rule.groupsAny() != null && rule.groupsAny().stream().noneMatch(viewer::inGroup)) {
            return "not in any of the rule's groups-any";
        }
        if (rule.groupsNone() != null) {
            for (String group : rule.groupsNone()) {
                if (viewer.inGroup(group)) return "in group " + group + " (groups-none)";
            }
        }
        return null;
    }

    /**
     * Why a {@code when} or {@code unless} hides something, or null. A kept book travels to other worlds and into
     * chests, so in the book anything that depends on the world is left out before the fact is even read.
     */
    private static String factSaysNo(String when, String unless, Environment env, boolean itemOnly) {
        for (String name : new String[] {when, unless}) {
            if (itemOnly && name != null && FactNames.dependsOnWorld(name)) {
                return "it depends on the world, and a kept book goes everywhere";
            }
        }
        if (when != null) {
            Object value = env.fact(when);
            if (!(value instanceof Boolean b)) return "fact " + when + " can't be read";
            if (!b) return FactNames.describe(when, false);
        }
        if (unless != null) {
            Object value = env.fact(unless);
            if (!(value instanceof Boolean b)) return "fact " + unless + " can't be read";
            if (b) return FactNames.describe(unless, true);
        }
        return null;
    }
}
