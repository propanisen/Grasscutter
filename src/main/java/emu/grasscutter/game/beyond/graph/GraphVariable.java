package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.net.proto.BeyondGraph.*;
import lombok.*;

/** A named value of an entity or of a node graph. */
@Getter
@AllArgsConstructor
public final class GraphVariable {
    private final String name;
    private final int type;
    @Setter private Object value;

    public _GraphCustomValue describe() {
        return _GraphCustomValue.newBuilder()
                .setKey(this.name)
                .setValue(GraphValues.write(this.type, this.value))
                .setName(_GraphHashedName.newBuilder().setText(this.name))
                .build();
    }

    static GraphVariable of(_GraphVariable variable) {
        int type = variable.getType().getType();
        if (type == 0) type = variable.getValue().getType();
        var value = GraphValues.read(variable.getValue());
        return new GraphVariable(
                variable.getKey(), type, value == null ? GraphValues.initial(type) : value);
    }
}
