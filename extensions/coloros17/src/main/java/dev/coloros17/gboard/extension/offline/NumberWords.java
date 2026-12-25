package dev.coloros17.gboard.extension.offline;

import dev.coloros17.gboard.extension.offline.DictationCleaner.Lang;
import dev.coloros17.gboard.extension.offline.DictationCleaner.Token;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Writes spelled-out numbers from 13 up as digits: "quatre cent trois" becomes 403. */
final class NumberWords {
    private static final Map<String, Integer> EN = map("zero 0 one 1 two 2 three 3 four 4 five 5 "
            + "six 6 seven 7 eight 8 nine 9 ten 10 eleven 11 twelve 12 thirteen 13 fourteen 14 "
            + "fifteen 15 sixteen 16 seventeen 17 eighteen 18 nineteen 19 twenty 20 thirty 30 "
            + "forty 40 fifty 50 sixty 60 seventy 70 eighty 80 ninety 90 hundred 100 thousand 1000");
    private static final Map<String, Integer> DE = map("null 0 ein 1 eins 1 zwei 2 zwo 2 drei 3 "
            + "vier 4 fünf 5 sechs 6 sieben 7 acht 8 neun 9 zehn 10 elf 11 zwölf 12 dreizehn 13 "
            + "vierzehn 14 fünfzehn 15 sechzehn 16 siebzehn 17 achtzehn 18 neunzehn 19 zwanzig 20 "
            + "dreißig 30 vierzig 40 fünfzig 50 sechzig 60 siebzig 70 achtzig 80 neunzig 90");
    private static final Map<String, Integer> FR = map("zéro 0 un 1 une 1 deux 2 trois 3 quatre 4 "
            + "cinq 5 six 6 sept 7 huit 8 neuf 9 dix 10 onze 11 douze 12 treize 13 quatorze 14 "
            + "quinze 15 seize 16 vingt 20 vingts 20 trente 30 quarante 40 cinquante 50 soixante 60 "
            + "septante 70 huitante 80 nonante 90 cent 100 cents 100 mille 1000");
    /** Smaller numbers read better as words ("zwei Freunde", "trois jours"). */
    private static final int SMALLEST = 13;

    private NumberWords() {
    }

    static boolean isNumberWord(String word) {
        // "un" / "une" / "ein" are articles far more often than numbers.
        if (word.equals("un") || word.equals("une") || word.equals("ein")) return false;
        return parse(word.split("-"), 0, 1, Lang.EN) >= 0 || parseGerman(word) >= 0
                || FR.containsKey(word.split("-")[0]) && FR.containsKey(lastPart(word));
    }

    private static String lastPart(String word) {
        return word.substring(word.lastIndexOf('-') + 1);
    }

    static void apply(List<Token> tokens, Lang lang) {
        for (int i = 0; i < tokens.size(); i++) {
            int run = 0;
            while (i + run < tokens.size() && isPart(tokens, i, i + run, lang)) {
                run++;
                if (tokens.get(i + run - 1).endsClause()) break;
            }
            if (run == 0) continue;
            long value = value(tokens, i, i + run, lang);
            // "thousand thanks" and "nineteen ninety" stay as they were spoken.
            if (value >= SMALLEST && !(run == 1 && isScale(tokens.get(i).key()))) {
                Token first = tokens.get(i);
                first.word = Long.toString(value);
                first.post = tokens.get(i + run - 1).post;
                tokens.subList(i + 1, i + run).clear();
            } else {
                i += run - 1;
            }
        }
    }

    private static boolean isScale(String word) {
        return word.equals("hundred") || word.equals("thousand") || word.equals("hundert")
                || word.equals("tausend") || word.equals("cent") || word.equals("cents")
                || word.equals("mille");
    }

    private static boolean isPart(List<Token> tokens, int start, int index, Lang lang) {
        String key = tokens.get(index).key();
        if (index > start && !tokens.get(index).lead.isEmpty()) return false;
        if (lang == Lang.DE) return index == start && parseGerman(key) >= 0;
        Map<String, Integer> words = lang == Lang.EN ? EN : FR;
        boolean joiner = key.equals(lang == Lang.EN ? "and" : "et");
        if (joiner) {
            if (index == start || index + 1 >= tokens.size()
                    || tokens.get(index - 1).endsClause()) return false;
            String previous = lastPart(tokens.get(index - 1).key());
            String next = tokens.get(index + 1).key();
            return lang == Lang.EN
                    ? (previous.equals("hundred") || previous.equals("thousand"))
                            && EN.containsKey(next.split("-")[0])
                    : FR.getOrDefault(previous, 0) >= 20 && (next.equals("un") || next.equals("une")
                            || next.equals("onze"));
        }
        for (String part : key.split("-")) {
            if (!words.containsKey(part) && !(lang == Lang.FR && part.equals("et"))) return false;
        }
        return !key.isEmpty();
    }

    private static long value(List<Token> tokens, int from, int to, Lang lang) {
        if (lang == Lang.DE) return parseGerman(tokens.get(from).key());
        StringBuilder all = new StringBuilder();
        for (int i = from; i < to; i++) all.append(tokens.get(i).key()).append('-');
        String[] parts = all.toString().split("-");
        return parse(parts, 0, parts.length, lang);
    }

    /** Returns -1 for anything that is not one well-formed number, such as a spoken phone number. */
    private static long parse(String[] parts, int from, int to, Lang lang) {
        Map<String, Integer> words = lang == Lang.EN ? EN : FR;
        long total = 0;
        long group = 0;
        long smallest = 1000;
        for (int i = from; i < to; i++) {
            if (parts[i].equals("and") || parts[i].equals("et")) continue;
            Integer word = words.get(parts[i]);
            if (word == null) return -1;
            if (word == 1000) {
                if (total > 0) return -1;
                total = Math.max(1, group) * 1000;
                group = 0;
                smallest = 1000;
            } else if (word == 100) {
                if (group > 9) return -1;
                group = Math.max(1, group) * 100;
                smallest = 100;
            } else if (lang == Lang.FR && word == 20 && group % 100 == 4) {
                group += 76;
                smallest = 20;
            } else if (lang == Lang.FR && word >= 10 && word < 20
                    && (group % 100 == 60 || group % 100 == 80)) {
                group += word;
                smallest = word == 10 ? 10 : 1;
            } else {
                boolean fits = word < smallest && !(word >= 10 && smallest <= 90)
                        && !(smallest <= 9) && !(word == 0 && to - from > 1);
                if (!fits) return -1;
                group += word;
                smallest = word >= 20 || word == 10 && lang == Lang.FR ? 10 : 1;
            }
        }
        return total + group;
    }

    static long parseGerman(String word) {
        if (word.isEmpty()) return -1;
        Integer direct = DE.get(word);
        if (direct != null) return direct;
        int thousand = word.indexOf("tausend");
        if (thousand >= 0) return scaled(word, thousand, 7, 1000);
        int hundred = word.indexOf("hundert");
        if (hundred >= 0) return scaled(word, hundred, 7, 100);
        int und = word.indexOf("und");
        if (und <= 0) return -1;
        Integer unit = DE.get(word.substring(0, und));
        Integer ten = DE.get(word.substring(und + 3));
        return unit != null && ten != null && unit >= 1 && unit <= 9 && ten >= 20 ? unit + ten : -1;
    }

    private static long scaled(String word, int at, int length, int scale) {
        long factor = at == 0 ? 1 : parseGerman(word.substring(0, at));
        String tail = word.substring(at + length);
        if (tail.startsWith("und") && DE.containsKey(tail.substring(3))) tail = tail.substring(3);
        long rest = tail.isEmpty() ? 0 : parseGerman(tail);
        return factor < 0 || rest < 0 || rest >= scale ? -1 : factor * scale + rest;
    }

    private static Map<String, Integer> map(String pairs) {
        Map<String, Integer> result = new HashMap<>();
        String[] parts = pairs.split(" ");
        for (int i = 0; i < parts.length; i += 2) {
            result.put(parts[i], Integer.parseInt(parts[i + 1]));
        }
        return result;
    }
}
