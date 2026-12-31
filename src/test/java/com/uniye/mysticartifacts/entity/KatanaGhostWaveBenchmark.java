package com.uniye.mysticartifacts.entity;

import java.util.ArrayList;
import java.util.List;

/**
 * 鬼刀剑气纯几何碰撞性能基准：模拟 1/10/30/100 道剑气每 tick 的精确阶段开销
 * （月牙分段扫掠 SAT：2 个实体 AABB + 2 个方块碰撞盒）。不依赖 Minecraft 运行时。
 */
public final class KatanaGhostWaveBenchmark {
    private KatanaGhostWaveBenchmark() {
    }

    public static void main(String[] args) {
        KatanaGhostWaveGeometry.Orientation orientation = KatanaGhostWaveGeometry.orientation(0.0F, 0.0F, 1.0F, 15.0F);
        List<KatanaGhostWaveGeometry.Bounds> blocks = new ArrayList<>();
        blocks.add(new KatanaGhostWaveGeometry.Bounds(-0.5, 0.0, 4.0, 0.5, 1.0, 5.0));
        blocks.add(new KatanaGhostWaveGeometry.Bounds(1.0, 0.0, 6.0, 1.5, 1.0, 7.0));
        KatanaGhostWaveGeometry.Bounds entityA = new KatanaGhostWaveGeometry.Bounds(-0.3, -0.7, 3.0, 0.3, 0.2, 3.6);
        KatanaGhostWaveGeometry.Bounds entityB = new KatanaGhostWaveGeometry.Bounds(-0.3, -0.7, 7.0, 0.3, 0.2, 7.6);
        int[] counts = {1, 10, 30, 100};
        int warmup = 2000;
        int iterations = 20000;
        for (int i = 0; i < warmup; i++) {
            sweepOnce(orientation, blocks, entityA, entityB);
        }
        System.out.println("waves,avg_ns_per_wave_tick,total_ms_for_" + iterations + "_ticks");
        for (int count : counts) {
            long start = System.nanoTime();
            float sink = 0.0F;
            for (int iteration = 0; iteration < iterations; iteration++) {
                for (int wave = 0; wave < count; wave++) {
                    sink += sweepOnce(orientation, blocks, entityA, entityB);
                }
            }
            long elapsed = System.nanoTime() - start;
            double avgNsPerWave = (double) elapsed / ((double) iterations * count);
            System.out.printf("%d,%.1f,%.2f%n", count, avgNsPerWave,
                    elapsed / 1000000.0);
            if (sink == Float.MIN_VALUE) {
                System.out.print("");
            }
        }
    }

    private static float sweepOnce(KatanaGhostWaveGeometry.Orientation orientation,
                                   List<KatanaGhostWaveGeometry.Bounds> blocks,
                                   KatanaGhostWaveGeometry.Bounds entityA,
                                   KatanaGhostWaveGeometry.Bounds entityB) {
        float result = 0.0F;
        float t = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0.0, 0.0, 0.0, orientation,
                0.0, 0.0, 1.0, entityA);
        if (Float.isFinite(t)) {
            result += t;
        }
        t = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0.0, 0.0, 0.0, orientation,
                0.0, 0.0, 1.0, entityB);
        if (Float.isFinite(t)) {
            result += t;
        }
        t = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(0.0, 0.0, 0.0, orientation,
                0.0, 0.0, 1.0, blocks);
        if (Float.isFinite(t)) {
            result += t;
        }
        return result;
    }
}
