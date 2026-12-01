package com.extantape.handbook.command;

import com.extantape.handbook.config.HandbookConfig;
import com.extantape.handbook.config.Rule;
import com.extantape.handbook.facts.FactNames;
import com.extantape.handbook.page.Page;
import com.extantape.handbook.page.PageLibrary;
import com.extantape.handbook.page.Section;
import com.extantape.handbook.render.Markup;
import com.extantape.handbook.visibility.Decision;
import com.extantape.handbook.visibility.Environment;
import com.extantape.handbook.visibility.Viewer;
import com.extantape.handbook.visibility.Visibility;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;

/**
 * The words behind {@code handbook why}, {@code check} and {@code admin}.
 *
 * <p>A player with {@code handbook.manage} who doesn't pass the admin locks ({@code withAdmin} false) gets the same
 * reports with admin pages left out, and without error details, which can quote a line of a file. Pages hidden because
 * their file is bad or refused are left out by name too: such a file can't be trusted to say whether it's an admin page,
 * and a refused override carries an admin page's id.
 */
public final class Reports {
    private Reports() {}

    /**
     * Whether a player asking for a report may be told about admin pages: only one who passes the same locks as for
     * reading them. {@code handbook.manage} alone isn't enough. If that can't be checked, the answer is no.
     */
    public static boolean playerMayHearAboutAdmin(Visibility visibility, Viewer asker,
                                                  Consumer<RuntimeException> failure) {
        try {
            return visibility.adminLock(asker) == null;
        } catch (RuntimeException e) {
            failure.accept(e);
            return false;
        }
    }

    /**
     * Whether a player may use why, who, check and reload. These name players, worlds and groups, so anyone under the
     * never-admin block is refused, whatever {@code handbook.manage} says. If that can't be checked, the answer is no.
     */
    public static boolean playerMayManage(Visibility visibility, Viewer asker, Consumer<RuntimeException> failure) {
        try {
            return visibility.neverAdmin(asker) == null && asker.has(HandbookCommand.MANAGE);
        } catch (RuntimeException e) {
            failure.accept(e);
            return false;
        }
    }

    /** What {@code handbook reload} says. */
    public static String reloaded(PageLibrary library, HandbookConfig config, boolean withAdmin) {
        long pages = library.pages().stream().filter(p -> withAdmin || !p.admin()).count();
        int problems = library.problems().size() + config.problems().size();
        return "Handbook reloaded: " + pages + " pages, " + problems + " problems. Run handbook check to see them.";
    }

    public static List<String> why(PageLibrary library, Visibility visibility, Viewer target, Environment env,
                                   String onlyId, boolean withAdmin) {
        List<String> out = new ArrayList<>();
        for (Page page : library.pages()) {
            if (onlyId != null && !page.id().equals(onlyId)) continue;
            if (page.admin() && !withAdmin) continue;
            Visibility.Result result = visibility.decide(page, target, env, false);
            out.add(page.id() + ": " + result.decision());
            Map<String, Decision> sections = result.sectionDecisions();
            sections.forEach((id, decision) -> {
                if (onlyId != null || !decision.shown()) out.add("  " + page.id() + "/" + id + ": " + decision);
            });
        }
        if (withAdmin) {
            library.hidden().forEach((id, reason) -> {
                if (onlyId == null || id.equals(onlyId)) out.add(id + ": hidden: " + reason);
            });
        }
        return out;
    }

    /** Whether there's a page by this id that this asker may be told about. */
    public static boolean known(PageLibrary library, String id, boolean withAdmin) {
        Page page = library.get(id);
        if (page != null) return withAdmin || !page.admin();
        return withAdmin && library.hidden().containsKey(id);
    }

    public static List<String> check(PageLibrary library, HandbookConfig config, Environment env,
                                     Predicate<String> knownIcon, boolean withAdmin) {
        List<String> out = new ArrayList<>();
        int ready = 0;
        int stale = 0;
        int off = 0;
        int refused = 0;
        Set<String> warnings = new LinkedHashSet<>();
        for (Page page : library.pages()) {
            if (page.admin() && !withAdmin) continue;
            String missing = Visibility.missing(page.needs(), env);
            String refusal = Visibility.refusal(page, config);
            Rule rule = config.rules().get(page.id());
            String state;
            if (config.broken() != null) {
                state = "hidden: config.yml can't be read";
                off++;
            } else if (page.admin() && config.adminBroken() != null) {
                state = "hidden: the never-admin settings can't be read";
                off++;
            } else if (refusal != null) {
                state = "hidden, " + (withAdmin ? refusal : "refused");
                refused++;
            } else if (missing != null) {
                state = "hidden, stale: " + missing;
                stale++;
            } else if (config.badRules().containsKey(page.id())) {
                state = "hidden: its rule can't be read";
                off++;
            } else if (rule != null && Boolean.FALSE.equals(rule.enabled())) {
                state = "hidden: switched off in config";
                off++;
            } else {
                state = "ready" + (rule != null ? ", with a config rule" : "");
                ready++;
            }
            out.add(page.id() + " [" + (page.admin() ? "admin" : "player") + ", " + page.layer() + "] " + state);
            for (Section section : page.sections()) {
                String key = page.id() + "/" + section.id();
                String sectionMissing = Visibility.missing(section.needs(), env);
                Rule sectionRule = config.rules().get(key);
                if (sectionMissing != null) out.add("  " + key + ": hidden, stale: " + sectionMissing);
                else if (config.badRules().containsKey(key)) out.add("  " + key + ": hidden: its rule can't be read");
                else if (sectionRule != null && Boolean.FALSE.equals(sectionRule.enabled())) {
                    out.add("  " + key + ": hidden: switched off in config");
                }
                if (missing == null && sectionMissing == null) staleCommands(key, section, env, warnings);
                factNames(key, section, warnings);
            }
            yesNo(page.id(), page.when(), warnings);
            yesNo(page.id(), page.unless(), warnings);
            if (!knownIcon.test(page.icon())) warnings.add(page.id() + ": no item is called " + page.icon());
        }
        if (withAdmin) library.hidden().forEach((id, reason) -> out.add(id + " [file] hidden: " + reason));
        if (withAdmin) {
            library.problems().forEach(warnings::add);
            warnings.addAll(config.problems());
        } else if (!library.problems().isEmpty() || !config.problems().isEmpty()) {
            warnings.add("There are problems in the page files or config. The server log has the details.");
        }
        unknownRules(library, config, withAdmin, warnings);
        for (String warning : warnings) out.add("! " + warning);
        out.add(ready + " ready, " + stale + " stale, " + off + " off, " + refused + " refused, "
                + library.hidden().size() + " bad files, " + warnings.size() + " warnings.");
        return out;
    }

    /** A command a page tells people to type that isn't there any more. */
    private static void staleCommands(String key, Section section, Environment env, Set<String> warnings) {
        for (String line : section.lines()) {
            for (Markup.Span span : Markup.parse(line).spans()) {
                if (span.suggest() == null) continue;
                String name = span.suggest().substring(1).split(" ", 2)[0];
                if (!name.isEmpty() && !env.commandPresent(name)) {
                    warnings.add(key + ": names /" + name + ", and there's no such command");
                }
            }
        }
    }

    private static void factNames(String key, Section section, Set<String> warnings) {
        for (String line : section.lines()) {
            Matcher m = FactNames.PLACEHOLDER.matcher(line);
            while (m.find()) {
                if (!FactNames.TEXT.contains(m.group(1))) {
                    warnings.add(key + ": no fact is called {" + m.group(1) + "}, so the section stays hidden");
                }
            }
        }
        yesNo(key, section.when(), warnings);
        yesNo(key, section.unless(), warnings);
    }

    private static void yesNo(String key, String fact, Set<String> warnings) {
        if (fact != null && !FactNames.YES_NO.contains(fact)) {
            warnings.add(key + ": no yes-or-no fact is called " + fact + ", so it stays hidden");
        }
    }

    private static void unknownRules(PageLibrary library, HandbookConfig config, boolean withAdmin,
                                     Set<String> warnings) {
        Set<String> keys = new TreeSet<>(config.rules().keySet());
        keys.addAll(config.badRules().keySet());
        for (String key : keys) {
            String[] parts = key.split("/", 2);
            if (parts[0].equals("more-commands")) {
                warnings.add("The More commands page isn't built yet, so the rule for " + key + " does nothing.");
                continue;
            }
            Page page = library.get(parts[0]);
            if (page == null) {
                if (!library.hidden().containsKey(parts[0]) && withAdmin) {
                    warnings.add("config.yml has a rule for " + key + ", and there's no such page");
                }
            } else if ((withAdmin || !page.admin()) && parts.length == 2
                    && page.sections().stream().noneMatch(s -> s.id().equals(parts[1]))) {
                warnings.add("config.yml has a rule for " + key + ", and " + parts[0] + " has no such section");
            }
        }
    }

    /**
     * The admin pages as plain text, for the console. The console is nobody in particular, so rules about groups,
     * worlds and permissions don't apply; a page that's switched off, refused or missing something stays hidden.
     */
    public static List<String> adminText(PageLibrary library, HandbookConfig config, Visibility visibility,
                                         Environment env) {
        if (config.broken() != null || config.adminBroken() != null) {
            return List.of("Admin pages are hidden until config.yml is fixed. Run: handbook check");
        }
        Viewer console = new Viewer() {
            @Override
            public boolean has(String permission) {
                return permission.equals(Visibility.ADMIN);
            }

            @Override
            public boolean isSet(String permission) {
                return permission.equals(Visibility.ADMIN);
            }

            @Override
            public String world() {
                return "";
            }
        };
        List<String> out = new ArrayList<>();
        for (Page page : library.pages()) {
            if (!page.admin()) continue;
            Visibility.Result result = visibility.decide(page, console, env, false);
            if (!result.shown()) continue;
            out.add("== " + page.title() + " (" + page.id() + ")");
            result.sections().forEach(s -> s.lines().forEach(
                    line -> out.add("  " + Markup.parse(line).plain())));
        }
        if (out.isEmpty()) out.add("No admin pages to show. Run: handbook check");
        return out;
    }
}
