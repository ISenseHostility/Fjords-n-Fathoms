package com.fjordsandfathoms.terrain;

/** Makes up a Nordic sounding name for every island. */
final class Names {
    private static final String[] FIRST = {
            "Skar", "Hest", "Rein", "Orm", "Storm", "Grim", "Raven", "Sol", "Hav", "Tind", "Lang", "Kval", "Sten", "Ulv", "Fal",
            "Vind", "Tord", "Myr", "Sel", "Gull", "Brim", "Is", "Eld", "Alk", "Lund", "Skum", "Vær", "Hjort", "Krak", "Nord"};
    private static final String[] JOIN = {"", "", "", "e", "a", "s"};
    private static final String[] LAST = {
            "øy", "øya", "holm", "holmen", "vik", "nes", "skjær", "tind", "fjell", "våg", "horn", "sund", "ness", "strand", "varde"};

    private Names() {
    }

    static String island(long seed) {
        Dice dice = new Dice(seed ^ 0x4E414D45L);
        String first = FIRST[dice.below(FIRST.length)];
        String join = JOIN[dice.below(JOIN.length)];
        String last = LAST[dice.below(LAST.length)];
        // "Isssund" is hard to pronounce, even in Norwegian.
        boolean plain = join.equals("s") && (first.endsWith("s") || last.startsWith("s"));
        return plain ? first + last : first + join + last;
    }
}
