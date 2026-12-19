package net.pugetovercast.drizzle;

import org.joml.Matrix4f;

/** Wave motion carried on an entity's render state from when it's prepared to when it's drawn. */
public interface WaveCarrier {
	void pugetDrizzle$setWave(Matrix4f transformAroundPivot, double ox, double oy, double oz);
	void pugetDrizzle$clearWave();
	/** Null when this entity isn't riding a swell. */
	Matrix4f pugetDrizzle$wave();
	double pugetDrizzle$ox();
	double pugetDrizzle$oy();
	double pugetDrizzle$oz();
}
