package dev.nexus.client.core;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Friends are never targeted by combat modules and are highlighted by render modules. */
public final class Friends {
    private final Set<String> names = Collections.synchronizedSet(new TreeSet<>(String.CASE_INSENSITIVE_ORDER));

    public boolean isFriend(String name) { return name != null && names.contains(name); }
    public boolean add(String name) { return names.add(name.toLowerCase(Locale.ROOT)); }
    public boolean remove(String name) { return names.remove(name); }
    public Set<String> all() { synchronized (names) { return Set.copyOf(names); } }
    public void setAll(Iterable<String> list) { names.clear(); for (String s : list) names.add(s); }
}
