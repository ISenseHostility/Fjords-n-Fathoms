import com.fjordsandfathoms.terrain.Island;
import com.fjordsandfathoms.terrain.Landmark;
import com.fjordsandfathoms.terrain.LandmarkKind;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Terrain;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;

/**
 * Prints where everything is in the Skerries of a world, one landmark in each line. Runs with the finished jar and no game:
 * java -cp the-mod.jar test/Landmarks.java 1
 */
public class Landmarks {
    public static void main(String[] arguments) throws Exception {
        Terrain terrain = Terrain.of(terrainSeed(Long.parseLong(arguments[0])));
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Island island = terrain.land().island(x, z);
                for (Landmark landmark : terrain.landmarks().inCell(x, z)) {
                    System.out.println("PLACE " + landmark.kind().key() + " " + landmark.x() + " " + landmark.y() + " " + landmark.z()
                            + " " + Long.toHexString(landmark.id()) + " " + (island == null ? "-" : island.name()));
                    if (landmark.kind() == LandmarkKind.SMOKE_SIGNAL) {
                        view(terrain, landmark);
                    }
                }
            }
        }
    }

    /** A place at sea from where a smoke signal can be seen. */
    private static void view(Terrain terrain, Landmark smoke) {
        for (int turn = 0; turn < 36; turn++) {
            int x = smoke.x() + (int) (Math.cos(Math.PI * turn / 18) * 90);
            int z = smoke.z() + (int) (Math.sin(Math.PI * turn / 18) * 90);
            if (terrain.land().height(x, z) < Skerries.SEA_LEVEL - 5 && terrain.landmarks().inSight(smoke, x + 0.5, Skerries.SEA_LEVEL + 3, z + 0.5)) {
                System.out.println("VIEW " + Long.toHexString(smoke.id()) + " " + x + " " + (Skerries.SEA_LEVEL + 1) + " " + z);
                return;
            }
        }
    }

    /** What BiomeManager.obfuscateSeed does. */
    private static long terrainSeed(long worldSeed) throws Exception {
        byte[] bytes = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(worldSeed).array();
        return ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(bytes)).order(ByteOrder.LITTLE_ENDIAN).getLong();
    }
}
