package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphValues.Vec;
import emu.grasscutter.net.proto.BeyondGraph._GraphQuaternion;

/** A rotation as a quaternion. The angles of the game turn around z first, then x, then y. */
public record GraphTurn(double x, double y, double z, double w) {
    static GraphTurn around(Vec axis, double degrees) {
        double half = Math.toRadians(degrees) / 2;
        double sin = Math.sin(half);
        return new GraphTurn(axis.x() * sin, axis.y() * sin, axis.z() * sin, Math.cos(half));
    }

    public static GraphTurn of(Vec angles) {
        return around(new Vec(0, 1, 0), angles.y())
                .times(around(new Vec(1, 0, 0), angles.x()))
                .times(around(new Vec(0, 0, 1), angles.z()));
    }

    /** First the other one, then this one. */
    GraphTurn times(GraphTurn o) {
        return new GraphTurn(
                this.w * o.x + this.x * o.w + this.y * o.z - this.z * o.y,
                this.w * o.y - this.x * o.z + this.y * o.w + this.z * o.x,
                this.w * o.z + this.x * o.y - this.y * o.x + this.z * o.w,
                this.w * o.w - this.x * o.x - this.y * o.y - this.z * o.z);
    }

    /** The shorter way to the other rotation, from 0 to 1. */
    GraphTurn towards(GraphTurn o, double part) {
        double cos = this.x * o.x + this.y * o.y + this.z * o.z + this.w * o.w;
        double sign = cos < 0 ? -1 : 1;
        double angle = Math.acos(Math.min(1, Math.abs(cos)));
        double a = 1 - part;
        double b = part;
        if (angle > 1e-4) {
            a = Math.sin((1 - part) * angle) / Math.sin(angle);
            b = Math.sin(part * angle) / Math.sin(angle);
        }
        b *= sign;
        var mixed =
                new GraphTurn(
                        a * this.x + b * o.x,
                        a * this.y + b * o.y,
                        a * this.z + b * o.z,
                        a * this.w + b * o.w);
        double length =
                Math.sqrt(
                        mixed.x * mixed.x
                                + mixed.y * mixed.y
                                + mixed.z * mixed.z
                                + mixed.w * mixed.w);
        return new GraphTurn(
                mixed.x / length, mixed.y / length, mixed.z / length, mixed.w / length);
    }

    /** The axis of the turn, as long as the angle in degrees. */
    Vec axis() {
        double sin = Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z);
        if (sin < 1e-6) return Vec.ZERO;
        double degrees = Math.toDegrees(2 * Math.atan2(sin, Math.abs(this.w)));
        double scale = (this.w < 0 ? -degrees : degrees) / sin;
        return new Vec(
                (float) (this.x * scale), (float) (this.y * scale), (float) (this.z * scale));
    }

    GraphTurn back() {
        return new GraphTurn(-this.x, -this.y, -this.z, this.w);
    }

    _GraphQuaternion describe() {
        return _GraphQuaternion.newBuilder()
                .setX((float) this.x)
                .setY((float) this.y)
                .setZ((float) this.z)
                .setW((float) this.w)
                .build();
    }

    Vec angles() {
        double sin = 2 * (this.w * this.x - this.y * this.z);
        double y;
        double z;
        if (Math.abs(sin) > 0.99999) {
            y = Math.atan2(this.w * this.y - this.x * this.z, 0.5 - this.y * this.y - this.z * this.z);
            z = 0;
        } else {
            y = Math.atan2(2 * (this.x * this.z + this.w * this.y), 1 - 2 * (this.x * this.x + this.y * this.y));
            z = Math.atan2(2 * (this.x * this.y + this.w * this.z), 1 - 2 * (this.x * this.x + this.z * this.z));
        }
        return new Vec(
                degrees(Math.asin(Math.max(-1, Math.min(1, sin)))), degrees(y), degrees(z));
    }

    private static float degrees(double angle) {
        double degrees = Math.toDegrees(angle) % 360;
        return (float) (degrees < 0 ? degrees + 360 : degrees);
    }
}
