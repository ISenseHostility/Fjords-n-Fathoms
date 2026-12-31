import com.fjordsandfathoms.terrain.*;
import java.util.*;

/** Counts landmarks and the time they take, over many seeds. */
public final class LandmarkCheck {
    public static void main(String[] args) {
        long start = System.nanoTime();
        int cells = 0;
        Map<LandmarkKind, Integer> counts = new EnumMap<>(LandmarkKind.class);
        Map<LandmarkKind, Integer> missing = new EnumMap<>(LandmarkKind.class);
        for (long seed = 0; seed < 40; seed++) {
            Landmarks marks = new Landmarks(new Skerries(seed * 7919));
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                Set<LandmarkKind> kinds = EnumSet.noneOf(LandmarkKind.class);
                for (Landmark l : marks.inCell(i, j)) { counts.merge(l.kind(), 1, Integer::sum); kinds.add(l.kind()); }
                if (i == 0 && j == 0) for (LandmarkKind k : LandmarkKind.values()) if (!kinds.contains(k)) missing.merge(k, 1, Integer::sum);
                cells++;
            }
        }
        System.out.printf("%d cells, %.1f ms each%n%s%nmissing on 40 first islands: %s%n", cells, (System.nanoTime() - start) / 1e6 / cells, counts, missing);
        Skerries land = new Skerries(42);
        start = System.nanoTime();
        double sum = 0;
        for (int x = 0; x < 640; x++) for (int z = 0; z < 640; z++) sum += land.column(x, z).height();
        System.out.printf("one chunk of columns: %.2f ms (%.0f)%n", (System.nanoTime() - start) / 1e6 / 1600, sum);
        double low = 999, high = -999; EnumMap<Ground, Integer> ground = new EnumMap<>(Ground.class);
        for (int x = -4000; x < 4000; x += 9) for (int z = -4000; z < 4000; z += 9) { var c = land.column(x, z); low = Math.min(low, c.height()); high = Math.max(high, c.height()); ground.merge(c.ground(), 1, Integer::sum); }
        System.out.println("lowest " + low + " highest " + high + " " + ground);
        System.out.println(new Landmarks(land).inCell(0, 0) + " " + land.island(0, 0).name());
        List<String> names = new ArrayList<>(); for (int i = -3; i < 3; i++) for (int j = -3; j < 3; j++) if (land.island(i, j) != null) names.add(land.island(i, j).name()); System.out.println(names);
    }
}
