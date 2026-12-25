package dev.coloros17.gboard.extension.offline;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Turns a raw offline transcript into the text the speaker meant, for English, German and French:
 * drops fillers and stutters, keeps the last version of a self-correction, and formats spoken
 * line breaks, lists and numbers.
 *
 * <p>It only removes, moves or reformats words that were spoken, so it can never answer a question,
 * translate, or make something up. When a pattern is not clear, the text stays as it is.
 */
public final class DictationCleaner {
    enum Lang { EN, DE, FR }

    private static final String SENTENCE_END = ".!?…";

    private static final Set<String> FILLERS_EN = set("um uh uhm umm uhh erm hmm mhm");
    private static final Set<String> FILLERS_DE = set("äh ähm ähem öh öhm ehm hm hmm mhm");
    private static final Set<String> FILLERS_FR = set("euh heu euhm hum hmm mhm");

    /** Small words people stutter on. Only these are merged when they are said twice in a row. */
    private static final Set<String> FUNCTION_EN = set("the a an i you he she it we they my your his "
            + "her our their this to of in on at for with from by and or but if so is are was were "
            + "can could will would should be have has do does me him them us as because when what");
    private static final Set<String> FUNCTION_DE = set("ich du er wir ihr es man mir dir ihm uns "
            + "euch mich dich ihn ein eine einen einem einer eines dem den des mein meine meinen dein "
            + "deine in im an am auf aus bei mit nach von vom zu zum zur für über um und oder aber "
            + "wenn weil dass ob ist sind war hat habe haben kann können will wird werden auch nicht "
            + "noch wie was als bis");
    private static final Set<String> FUNCTION_FR = set("le la les un une des du de d je j tu il elle "
            + "on ils elles ce cet cette ces mon ma mes ton ta tes son sa ses notre votre leur à au "
            + "aux en dans sur pour par avec sans et ou mais si que qui est sont était a ont ne pas "
            + "me te se lui y plus comme");

    private static final Set<String> SUBJECTS_EN = set("i you he she it we they that this");
    private static final Set<String> SUBJECTS_DE = set("ich du er sie es wir ihr man das");
    private static final Set<String> SUBJECTS_FR = set("je j' tu il elle on nous vous ils elles "
            + "c'est ce ça");

    private static final Set<String> GREETINGS = set("hello hi hey dear hallo hey liebe lieber guten "
            + "moin servus bonjour bonsoir salut coucou cher chère yes ja oui okay ok");

    private static final Set<String> ELISIONS = set("l d j m n s t c qu");

    private static final Set<String> CLAUSE_WORDS_DE = set("dass weil wenn ob obwohl damit sodass "
            + "bevor nachdem während falls sobald solange aber sondern denn");

    /** Correction cues. A leading '~' marks weak cues that need two words of the same kind. */
    private static final String[] CUES_EN = {"oh no wait", "no wait", "wait no", "no sorry",
            "sorry no", "sorry i mean", "sorry i meant", "no i mean", "no i meant", "i mean",
            "i meant", "or rather", "make that", "correction", "sorry", "no", "~wait", "~actually"};
    private static final String[] CUES_DE = {"ach nein", "ach nee", "nein warte", "nein moment",
            "nein sorry", "sorry nein", "nein quatsch", "quatsch nein", "nein ich meine",
            "ich meine", "ich meinte", "besser gesagt", "vielmehr", "korrektur", "quatsch",
            "entschuldigung", "sorry", "nein", "nee", "~moment", "~warte", "~halt"};
    private static final String[] CUES_FR = {"ah non", "non attends", "attends non", "non pardon",
            "pardon non", "non je veux dire", "je veux dire", "je voulais dire", "ou plutôt",
            "correction", "pardon", "non", "~plutôt", "~enfin", "~attends"};

    private static final Set<String> DAYS_AND_MONTHS = set("monday tuesday wednesday thursday friday "
            + "saturday sunday today tomorrow yesterday tonight montag dienstag mittwoch donnerstag "
            + "freitag samstag sonnabend sonntag heute morgen gestern übermorgen lundi mardi mercredi "
            + "jeudi vendredi samedi dimanche aujourd'hui demain hier january february march april "
            + "may june july august september october november december januar februar märz mai juni "
            + "juli oktober dezember janvier février mars avril juin juillet août septembre octobre "
            + "novembre décembre");

    private static final String[][] ORDINALS = {
            {"first", "firstly", "erstens", "premièrement"},
            {"second", "secondly", "zweitens", "deuxièmement", "secondement"},
            {"third", "thirdly", "drittens", "troisièmement"},
            {"fourth", "fourthly", "viertens", "quatrièmement"},
            {"fifth", "fifthly", "fünftens", "cinquièmement"},
            {"sixth", "sixthly", "sechstens", "sixièmement"},
            {"seventh", "seventhly", "siebtens", "septièmement"},
    };

    private DictationCleaner() {
    }

    /**
     * @param transcript text from the speech model
     * @param before     text in front of the cursor, may be null
     * @param localeHint keyboard language, only used when the text itself gives no clue
     */
    public static String clean(String transcript, CharSequence before, Locale localeHint) {
        if (transcript == null) {
            return "";
        }
        String source = transcript.replace('’', '\'').replace('\u00a0', ' ')
                .replace('\u202f', ' ').trim();
        if (source.isEmpty()) {
            return "";
        }
        try {
            Lang lang = detect(source, localeHint);
            List<Token> tokens = tokenize(source);
            spokenBreaks(tokens);
            removeFillers(tokens, lang);
            mergeRepeats(tokens, lang);
            applyCorrections(tokens, lang);
            mergeRepeats(tokens, lang);
            NumberWords.apply(tokens, lang);
            formatLists(tokens);
            capitalizeLines(tokens);
            fitIntoContext(tokens, before, lang);
            String result = join(tokens);
            return result.isEmpty() ? "" : result;
        } catch (RuntimeException unexpected) {
            return source;
        }
    }

    // --- language -------------------------------------------------------------------------------

    static Lang detect(String text, Locale hint) {
        int en = 0;
        int de = 0;
        int fr = 0;
        for (Token token : tokenize(text)) {
            String word = token.key();
            int apostrophe = word.indexOf('\'');
            if (apostrophe > 0 && ELISIONS.contains(word.substring(0, apostrophe))) {
                fr += 2;
                word = word.substring(apostrophe + 1);
            }
            if (FUNCTION_EN.contains(word) || FILLERS_EN.contains(word)) en++;
            if (FUNCTION_DE.contains(word) || FILLERS_DE.contains(word)
                    || word.equals("die") || word.equals("der") || word.equals("das")) de++;
            if (FUNCTION_FR.contains(word) || FILLERS_FR.contains(word)) fr++;
            if (word.indexOf('ß') >= 0 || word.indexOf('ä') >= 0 || word.indexOf('ö') >= 0) de++;
            if (word.indexOf('é') >= 0 || word.indexOf('è') >= 0 || word.indexOf('ê') >= 0
                    || word.indexOf('ç') >= 0 || word.indexOf('œ') >= 0) fr++;
        }
        String tag = hint == null ? "" : hint.getLanguage();
        int best = Math.max(en, Math.max(de, fr));
        if (tag.equals("de") && de == best) return Lang.DE;
        if (tag.equals("fr") && fr == best) return Lang.FR;
        if (tag.equals("en") && en == best) return Lang.EN;
        return de == best ? Lang.DE : fr == best ? Lang.FR : Lang.EN;
    }

    // --- spoken line breaks ---------------------------------------------------------------------

    private static final String[][] BREAKS = {
            {"new paragraph", "\n\n"}, {"neuer absatz", "\n\n"}, {"nouveau paragraphe", "\n\n"},
            {"new line", "\n"}, {"newline", "\n"}, {"neue zeile", "\n"}, {"à la ligne", "\n"},
            {"nouvelle ligne", "\n"}, {"bullet point", "\n• "}, {"stichpunkt", "\n• "},
    };
    /** "a new line of products" is content, not a command. */
    private static final Set<String> NOT_A_BREAK_AFTER = set("a an the this that our my your one "
            + "eine einer einen ein die der den das diese dieser jede jeder pro une la cette chaque "
            + "aller passer revenir retour va allez pêche whole entire each every");
    private static final Set<String> NOT_A_BREAK_BEFORE = set("of von für de des du d'attente");

    private static void spokenBreaks(List<Token> tokens) {
        for (String[] rule : BREAKS) {
            String[] phrase = rule[0].split(" ");
            for (int i = 0; i + phrase.length <= tokens.size(); i++) {
                if (!matches(tokens, i, phrase)) continue;
                int end = i + phrase.length;
                if (i > 0 && !tokens.get(i - 1).endsClause()
                        && NOT_A_BREAK_AFTER.contains(tokens.get(i - 1).key())) continue;
                if (end < tokens.size() && !tokens.get(end - 1).endsClause()
                        && NOT_A_BREAK_BEFORE.contains(tokens.get(end).key())) continue;
                String pending = tokens.get(i).lead;
                String carried = tokens.get(end - 1).post;
                remove(tokens, i, end);
                if (i > 0 && tokens.get(i - 1).post.startsWith(",")) tokens.get(i - 1).post = "";
                if (i > 0 && isSentenceEnd(carried) && tokens.get(i - 1).post.isEmpty()
                        && i == tokens.size()) tokens.get(i - 1).post = carried.trim();
                if (i < tokens.size()) {
                    Token next = tokens.get(i);
                    next.lead = (pending.contains("\n") ? pending : "") + rule[1];
                    next.capitalize();
                }
                i--;
            }
        }
    }

    // --- fillers --------------------------------------------------------------------------------

    private static void removeFillers(List<Token> tokens, Lang lang) {
        Set<String> fillers = lang == Lang.EN ? FILLERS_EN : lang == Lang.DE ? FILLERS_DE : FILLERS_FR;
        for (int i = 0; i < tokens.size(); i++) {
            if (fillers.contains(tokens.get(i).key())) {
                dropFiller(tokens, i, i + 1, lang);
                i--;
            } else if (lang == Lang.EN && i > 0 && matches(tokens, i, "you", "know")
                    && tokens.get(i - 1).post.equals(",") && tokens.get(i + 1).post.equals(",")) {
                dropFiller(tokens, i, i + 2, lang);
                i--;
            }
        }
    }

    private static void dropFiller(List<Token> tokens, int from, int to, Lang lang) {
        Token last = tokens.get(to - 1);
        String after = last.post;
        boolean startsSentence = from == 0 || tokens.get(from - 1).endsSentence()
                || tokens.get(from).lead.contains("\n");
        String lead = tokens.get(from).lead;
        remove(tokens, from, to);
        if (startsSentence) {
            if (from < tokens.size()) {
                tokens.get(from).capitalize();
                if (lead.contains("\n")) tokens.get(from).lead = lead;
            }
            return;
        }
        Token previous = tokens.get(from - 1);
        if (isSentenceEnd(after)) {
            previous.post = after;
        } else if (previous.post.equals(",") && after.equals(",")
                && !keepsComma(tokens, from, lang)) {
            previous.post = "";
        }
    }

    /** A comma around a filler stays only in a list ("milk, eggs, uh, bread") or a German clause. */
    private static boolean keepsComma(List<Token> tokens, int next, Lang lang) {
        if (next >= tokens.size()) return false;
        if (lang == Lang.DE && CLAUSE_WORDS_DE.contains(tokens.get(next).key())) return true;
        int start = next - 1;
        while (start > 0 && next - start <= 3 && !tokens.get(start - 1).endsClause()) start--;
        if (next - start > 3) return false;
        boolean opening = start == 0 || tokens.get(start - 1).endsSentence();
        if (opening) return GREETINGS.contains(tokens.get(start).key());
        // "ob du, äh, am Samstag" is one clause, not a list item.
        return !functionWords(lang).contains(tokens.get(next - 1).key());
    }

    // --- repeats --------------------------------------------------------------------------------

    private static void mergeRepeats(List<Token> tokens, Lang lang) {
        Set<String> function = functionWords(lang);
        for (int i = 0; i < tokens.size(); i++) {
            for (int n = 6; n >= 1; n--) {
                if (i + 2 * n > tokens.size() || !isRepeat(tokens, i, n)) continue;
                Token first = tokens.get(i);
                String joint = tokens.get(i + n - 1).post;
                boolean stutter = function.contains(first.key());
                boolean clear = n >= 3 || !joint.isEmpty() && n >= 2 || stutter;
                // "die, die" and "nous nous" are ordinary grammar.
                if (n == 1 && (!joint.isEmpty() || !stutter)) continue;
                if (n == 2 && first.key().equals(tokens.get(i + 1).key())) continue;
                if (!clear) continue;
                String lead = first.lead;
                boolean upper = first.startsUpper();
                remove(tokens, i, i + n);
                tokens.get(i).lead = lead;
                if (upper) tokens.get(i).capitalize();
                i = Math.max(-1, i - 1);
                break;
            }
        }
    }

    private static boolean isRepeat(List<Token> tokens, int start, int n) {
        for (int k = 0; k < n; k++) {
            Token a = tokens.get(start + k);
            Token b = tokens.get(start + n + k);
            if (!a.key().equals(b.key()) || a.key().isEmpty() || a.isNumber()) return false;
            if (k < n - 1 && !a.post.equals(b.post)) return false;
            if (!b.lead.isEmpty()) return false;
        }
        String joint = tokens.get(start + n - 1).post;
        return joint.isEmpty() || joint.equals(",") || joint.equals("...") || joint.equals("…")
                || joint.equals("-") || joint.equals("–");
    }

    // --- self-corrections -----------------------------------------------------------------------

    private static void applyCorrections(List<Token> tokens, Lang lang) {
        String[] cues = lang == Lang.EN ? CUES_EN : lang == Lang.DE ? CUES_DE : CUES_FR;
        for (int i = 1; i < tokens.size(); i++) {
            for (String entry : cues) {
                boolean weak = entry.startsWith("~");
                String[] cue = (weak ? entry.substring(1) : entry).split(" ");
                if (!matches(tokens, i, cue) || !tokens.get(i).lead.isEmpty()) continue;
                Token before = tokens.get(i - 1);
                // The speaker breaks off, so the model writes a pause in front of the cue.
                boolean pause = before.post.equals(",") || before.post.equals(".")
                        || before.post.equals("...") || before.post.equals("…")
                        || before.post.equals("-") || before.post.equals("–");
                int replacement = i + cue.length;
                if (!pause || replacement >= tokens.size()
                        || tokens.get(replacement - 1).endsSentence()) continue;
                // The separated prefix in "Ruf Thomas an, nein, Stefan" belongs after the name.
                if (lang == Lang.DE && i >= 2 && before.key().equals("an")
                        && (entry.equals("nein") || entry.equals("nee"))
                        && tokens.get(i - 2).isName() && tokens.get(replacement).isName()
                        && (replacement + 1 == tokens.size() || tokens.get(replacement).endsClause())
                        && tokens.subList(Math.max(0, i - 6), i - 2).stream().anyMatch(t ->
                            Arrays.asList("ruf", "rufe", "ruft", "rufen", "rufst").contains(t.key()))) {
                    Token name = tokens.get(replacement);
                    tokens.get(i - 2).word = name.word;
                    before.post = name.post;
                    tokens.subList(i, replacement + 1).clear();
                    break;
                }
                int start = correctionStart(tokens, i, replacement, weak, lang);
                if (start < 0) continue;
                boolean upper = tokens.get(start).startsUpper()
                        && (start == 0 || tokens.get(start - 1).endsSentence());
                String lead = tokens.get(start).lead;
                remove(tokens, start, replacement);
                tokens.get(start).lead = lead;
                if (upper) tokens.get(start).capitalize();
                i = Math.max(0, start - 1);
                break;
            }
        }
    }

    /** Where the wrong part begins, or -1 when the sentence is not clearly a correction. */
    private static int correctionStart(List<Token> tokens, int cue, int replacement, boolean weak,
            Lang lang) {
        Set<String> subjects = lang == Lang.EN ? SUBJECTS_EN
                : lang == Lang.DE ? SUBJECTS_DE : SUBJECTS_FR;
        int sentence = cue - 1;
        while (sentence > 0 && !tokens.get(sentence - 1).endsSentence()
                && tokens.get(sentence).lead.isEmpty()) sentence--;
        Token first = tokens.get(replacement);
        String key = first.key();
        if (!weak) {
            // "am Dienstag, nein, am Mittwoch": both versions begin with the same word.
            for (int i = cue - 1; i >= Math.max(sentence, cue - 6); i--) {
                if (!tokens.get(i).key().equals(key) || first.isNumber()) continue;
                if (subjects.contains(key)
                        && (replacement + 1 >= tokens.size() || i + 1 >= cue
                        || !tokens.get(i + 1).key().equals(tokens.get(replacement + 1).key()))) {
                    break;
                }
                return i;
            }
        }
        // "Tuesday, no, Wednesday" / "five o'clock, sorry, six o'clock": same kind of word.
        for (int i = cue - 1; i >= Math.max(sentence, cue - 3); i--) {
            Token wrong = tokens.get(i);
            boolean unitsMatch = true;
            for (int k = 1; i + k < cue; k++) {
                unitsMatch &= replacement + k < tokens.size()
                        && tokens.get(i + k).key().equals(tokens.get(replacement + k).key());
            }
            if (first.isNumber() && wrong.isNumber()) {
                while (i > sentence && tokens.get(i - 1).isNumber()
                        && !tokens.get(i - 1).endsClause()) i--;
                return i;
            }
            if (DAYS_AND_MONTHS.contains(key) && DAYS_AND_MONTHS.contains(wrong.key())) return i;
            if (!weak && unitsMatch && i > sentence && first.isName() && wrong.isName()) return i;
        }
        return -1;
    }

    // --- lists ----------------------------------------------------------------------------------

    private static final int MAX_ITEM_WORDS = 13;

    private static void formatLists(List<Token> tokens) {
        List<Integer> marks = new ArrayList<>();
        for (int i = 0; i < tokens.size() && marks.size() < ORDINALS.length; i++) {
            if (!Arrays.asList(ORDINALS[marks.size()]).contains(tokens.get(i).key())) continue;
            boolean atStart = i == 0 || tokens.get(i - 1).endsClause()
                    || !tokens.get(i).lead.isEmpty();
            boolean english = !tokens.get(i).key().endsWith("ns")
                    && !tokens.get(i).key().endsWith("ment");
            // "First, ..." is a list item, "first class" is not.
            if (!english && i > 0 && isAnd(tokens.get(i - 1).key())) atStart = true;
            if (atStart && (!english || tokens.get(i).post.equals(",")
                    || tokens.get(i).post.equals(":"))) marks.add(i);
        }
        if (marks.size() < 2) return;
        for (int n = 0; n + 1 < marks.size(); n++) {
            // Long points are an argument in running text, not a list.
            if (marks.get(n + 1) - marks.get(n) > MAX_ITEM_WORDS) return;
        }
        for (int n = marks.size() - 1; n >= 0; n--) {
            int mark = marks.get(n);
            int next = n + 1 < marks.size() ? marks.get(n + 1) : -1;
            int end = next >= 0 ? next - 1 : mark + 1;
            if (next < 0) {
                while (end < tokens.size() - 1 && !tokens.get(end).endsSentence()) end++;
                if (end + 1 < tokens.size() && tokens.get(end + 1).lead.isEmpty()) {
                    tokens.get(end + 1).lead = "\n";
                }
            }
            if (end >= tokens.size() || end <= mark) return;
            if (next >= 0 && end > mark + 1 && isAnd(tokens.get(end).key())) {
                tokens.remove(end);
                end--;
            }
            Token last = tokens.get(end);
            if (last.post.equals(",") || last.post.equals(";") || last.post.isEmpty()) {
                last.post = ".";
            }
            Token item = tokens.get(mark + 1);
            item.lead = (mark == 0 ? "" : "\n") + (n + 1) + ". ";
            item.capitalize();
            tokens.remove(mark);
        }
    }

    private static boolean isAnd(String word) {
        return word.equals("and") || word.equals("und") || word.equals("et");
    }

    // --- finishing ------------------------------------------------------------------------------

    private static void capitalizeLines(List<Token> tokens) {
        for (int i = 0; i < tokens.size(); i++) {
            if (i == 0 || tokens.get(i).lead.contains("\n")) {
                tokens.get(i).capitalize();
            }
        }
    }

    private static void fitIntoContext(List<Token> tokens, CharSequence before, Lang lang) {
        if (tokens.isEmpty()) return;
        String context = before == null ? "" : before.toString();
        String trimmed = context.trim();
        boolean freshLine = trimmed.isEmpty() || context.endsWith("\n")
                || (SENTENCE_END + ":•").indexOf(trimmed.charAt(trimmed.length() - 1)) >= 0;
        Token first = tokens.get(0);
        if (!freshLine && first.lead.isEmpty()) {
            Set<String> function = functionWords(lang);
            if (function.contains(first.key()) && !first.key().equals("i")) first.lowercase();
        }
        // One or two words are a name, a search or an answer, not a sentence.
        Token last = tokens.get(tokens.size() - 1);
        if (tokens.size() <= 2 && last.post.equals(".")) last.post = "";
    }

    // --- tokens ---------------------------------------------------------------------------------

    static final class Token {
        /** Line break or list marker in front of the word. */
        String lead = "";
        String pre = "";
        String word;
        String post = "";

        Token(String word) {
            this.word = word;
        }

        String key() {
            return word.toLowerCase(Locale.ROOT);
        }

        boolean endsSentence() {
            return isSentenceEnd(post);
        }

        boolean endsClause() {
            return !post.isEmpty();
        }

        boolean startsUpper() {
            return !word.isEmpty() && Character.isUpperCase(word.charAt(0));
        }

        boolean isNumber() {
            return !word.isEmpty() && Character.isDigit(word.charAt(0))
                    || NumberWords.isNumberWord(key());
        }

        boolean isName() {
            return startsUpper() && word.length() > 1 && !isNumber();
        }

        void capitalize() {
            if (!word.isEmpty() && Character.isLowerCase(word.charAt(0))) {
                word = Character.toUpperCase(word.charAt(0)) + word.substring(1);
            }
        }

        void lowercase() {
            if (startsUpper()) word = Character.toLowerCase(word.charAt(0)) + word.substring(1);
        }
    }

    static List<Token> tokenize(String text) {
        List<Token> tokens = new ArrayList<>();
        String opening = "";
        for (String part : text.split("\\s+")) {
            int start = 0;
            int end = part.length();
            while (start < end && isOpening(part.charAt(start))) start++;
            while (end > start && isClosing(part.charAt(end - 1))) end--;
            if (start == end && part.length() > 0 && isOpening(part.charAt(0))) {
                opening += part + " ";
                continue;
            }
            if (start == end) {
                // French puts a space in front of ? ! : ;
                if (!tokens.isEmpty()) tokens.get(tokens.size() - 1).post += " " + part;
                continue;
            }
            Token token = new Token(part.substring(start, end));
            token.pre = opening + part.substring(0, start);
            opening = "";
            token.post = part.substring(end);
            tokens.add(token);
        }
        if (!opening.isEmpty() && !tokens.isEmpty()) {
            tokens.get(tokens.size() - 1).post += " " + opening.trim();
        }
        return tokens;
    }

    private static boolean isOpening(char c) {
        return "\"'„“«‚([¿¡".indexOf(c) >= 0;
    }

    private static boolean isClosing(char c) {
        return ".,;:!?…\"”“»)]–-".indexOf(c) >= 0;
    }

    private static boolean isSentenceEnd(String post) {
        for (int i = 0; i < post.length(); i++) {
            if (SENTENCE_END.indexOf(post.charAt(i)) >= 0) return true;
        }
        return false;
    }

    static boolean matches(List<Token> tokens, int start, String... phrase) {
        if (start + phrase.length > tokens.size()) return false;
        for (int k = 0; k < phrase.length; k++) {
            if (!tokens.get(start + k).key().equals(phrase[k])) return false;
            if (k < phrase.length - 1 && tokens.get(start + k).endsSentence()) return false;
        }
        return true;
    }

    private static void remove(List<Token> tokens, int from, int to) {
        tokens.subList(from, to).clear();
    }

    private static String join(List<Token> tokens) {
        StringBuilder out = new StringBuilder();
        for (Token token : tokens) {
            if (out.length() > 0 && !token.lead.startsWith("\n")) out.append(' ');
            out.append(token.lead).append(token.pre).append(token.word).append(token.post);
        }
        return out.toString().trim();
    }

    private static Set<String> functionWords(Lang lang) {
        return lang == Lang.EN ? FUNCTION_EN : lang == Lang.DE ? FUNCTION_DE : FUNCTION_FR;
    }

    static Set<String> set(String words) {
        return new HashSet<>(Arrays.asList(words.split(" ")));
    }
}
