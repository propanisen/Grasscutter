package emu.grasscutter.data.excels;

import emu.grasscutter.data.*;
import java.util.List;
import lombok.Getter;

@Getter
@ResourceType(name = "GalleryExcelConfigData.json")
public class GalleryData extends GameResource {
    @Getter(onMethod_ = @Override)
    private int id;

    private int sceneId;

    /** In seconds, 0 for one without a limit. */
    private int duration;

    private boolean canInterruptByClient;

    /** Abilities or groups of them that the characters, and the team, have while it runs. */
    private List<String> abilityGroupList = List.of();

    private List<String> teamAbilityGroupList = List.of();

    /** Of these a script picks one. */
    private List<String> selectableAbilityGroups = List.of();

    private List<String> selectableTeamAbilityGroupList = List.of();
}
