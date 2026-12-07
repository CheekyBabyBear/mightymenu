package dev.nexus.client.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class Waypoints {
    public record Waypoint(String name, String world, String dimension, int x, int y, int z, int color) {}

    private final List<Waypoint> list = new ArrayList<>();

    public synchronized void add(Waypoint w) { list.removeIf(o -> o.name.equalsIgnoreCase(w.name) && o.world.equals(w.world)); list.add(w); }
    public synchronized boolean remove(String name, String world) { return list.removeIf(o -> o.name.equalsIgnoreCase(name) && o.world.equals(world)); }
    public synchronized List<Waypoint> forWorld(String world, String dim) {
        return list.stream().filter(w -> w.world.equals(world) && w.dimension.equals(dim)).toList();
    }
    public synchronized List<Waypoint> all() { return List.copyOf(list); }
    public synchronized void setAll(List<Waypoint> l) { list.clear(); list.addAll(l); }
    public synchronized Optional<Waypoint> find(String name, String world) {
        return list.stream().filter(w -> w.name.equalsIgnoreCase(name) && w.world.equals(world)).findFirst();
    }
}
