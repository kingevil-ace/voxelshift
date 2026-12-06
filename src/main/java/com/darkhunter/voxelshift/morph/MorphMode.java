package com.darkhunter.voxelshift.morph;

public enum MorphMode {
    HUMAN(0),
    SWARM(1),
    CUBE(2),
    BLOCK(3),
    MOB(4),
    PLAYER(5);

    public final int id;

    MorphMode(int id) {
        this.id = id;
    }

    public static MorphMode byId(int id) {
        for (MorphMode mode : values()) {
            if (mode.id == id) return mode;
        }
        return HUMAN;
    }

    public boolean isDisguised() {
        return this == BLOCK || this == MOB || this == PLAYER;
    }

    public boolean isParticleOnly() {
        return this == SWARM || this == CUBE;
    }
}
