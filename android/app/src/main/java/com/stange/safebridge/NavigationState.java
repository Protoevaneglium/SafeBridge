package com.stange.safebridge;

import java.util.ArrayList;

/** Navigation coordinates only. No answers, planning details or calculator input. */
public final class NavigationState {
    private static final int LIMIT = 32;
    private final ArrayList<String> routes = new ArrayList<>();
    private final ArrayList<Integer> scrollOffsets = new ArrayList<>();

    public NavigationState() { reset(); }
    public String route() { return routes.get(routes.size() - 1); }
    public int scrollPosition() { return scrollOffsets.get(scrollOffsets.size() - 1); }
    public void reset() {
        routes.clear(); scrollOffsets.clear();
        routes.add("home"); scrollOffsets.add(0);
    }
    public void updateScroll(int scroll) { scrollOffsets.set(scrollOffsets.size() - 1, Math.max(0, scroll)); }
    private static boolean valid(String route) {
        return route != null && route.matches("[a-z][a-z0-9_-]{0,31}");
    }
    /** Returns whether the route changed; repeated current-route taps do not push. */
    public boolean go(String route, int currentScroll) {
        if (!valid(route)) return false;
        updateScroll(currentScroll);
        if ("home".equals(route)) {
            boolean changed = routes.size() > 1 || scrollPosition() != 0;
            reset();
            return changed;
        }
        if (route.equals(route())) return false;
        if (routes.size() == LIMIT) { routes.remove(1); scrollOffsets.remove(1); }
        routes.add(route); scrollOffsets.add(0);
        return true;
    }
    /** Pops a section immediately; scroll position never consumes Back. */
    public boolean back(int currentScroll) {
        updateScroll(currentScroll);
        if (routes.size() == 1) return false;
        routes.remove(routes.size() - 1); scrollOffsets.remove(scrollOffsets.size() - 1);
        return true;
    }
    public String[] routes() { return routes.toArray(new String[0]); }
    public int[] scrollPositions() {
        int[] result = new int[scrollOffsets.size()];
        for (int i = 0; i < result.length; i++) result[i] = scrollOffsets.get(i);
        return result;
    }
    /** Restores trusted app navigation Bundle values, failing closed to Home. */
    public void restore(String[] restoredRoutes, int[] restoredScrolls) {
        reset();
        if (restoredRoutes == null || restoredScrolls == null ||
                restoredRoutes.length != restoredScrolls.length ||
                restoredRoutes.length == 0 || restoredRoutes.length > LIMIT ||
                !"home".equals(restoredRoutes[0])) return;
        for (int i = 0; i < restoredRoutes.length; i++) {
            if (!valid(restoredRoutes[i]) || restoredScrolls[i] < 0 ||
                    (i > 0 && ("home".equals(restoredRoutes[i]) ||
                    restoredRoutes[i].equals(restoredRoutes[i - 1])))) return;
        }
        routes.clear(); scrollOffsets.clear();
        for (int i = 0; i < restoredRoutes.length; i++) {
            routes.add(restoredRoutes[i]); scrollOffsets.add(restoredScrolls[i]);
        }
    }
}
