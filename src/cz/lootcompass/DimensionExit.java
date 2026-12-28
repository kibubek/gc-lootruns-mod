package cz.lootcompass;

import cz.lootcompass.Book.Route;
import java.lang.ref.WeakReference;

/** A world unload can be a transfer, a respawn, or a disconnect. Wait for the next playable world. */
final class DimensionExit {
    record Departed(Route route,String server) {}
    private Departed pending;
    private String from;
    private WeakReference<Object> connection;

    void leave(Route active,String server,String dimension,Object session) {
        if (active==null || active.finished || dimension==null || session==null) return;
        pending=new Departed(active,server);
        from=dimension;
        // A disconnected network session must not keep its old world alive.
        connection=new WeakReference<>(session);
    }

    Departed arrive(String dimension,Object session) {
        if (pending==null || dimension==null || session==null) return null;
        Departed old=pending;
        pending=null;
        return connection.get()==session && !dimension.equals(from) && !old.route().finished?old:null;
    }
}
