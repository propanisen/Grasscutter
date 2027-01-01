package emu.grasscutter.data.excels;

import emu.grasscutter.data.*;
import emu.grasscutter.game.world.Position;
import java.util.List;
import lombok.Getter;

/** A region of bounties with the places of its clues and of its enemies. */
@ResourceType(name = "HuntingRegionExcelConfigData.json")
@Getter
public class HuntingRegionData extends GameResource {
    private int id;
    private List<Float> centerPosList = List.of();
    private float centerRadius;
    private List<Integer> clueGroup = List.of();
    private List<Integer> destinationGroup = List.of();
    /** The enemies this region belongs to; empty when any enemy of the city can appear. */
    private List<Integer> certainFinalMonsterId = List.of();

    @Override
    public int getId() {
        return id;
    }

    /** Whether a position lies in the circle of the region; the height does not matter. */
    public boolean contains(Position position) {
        if (centerPosList.size() < 3) return false;
        double x = position.getX() - centerPosList.get(0);
        double z = position.getZ() - centerPosList.get(2);
        return x * x + z * z <= centerRadius * centerRadius;
    }
}
