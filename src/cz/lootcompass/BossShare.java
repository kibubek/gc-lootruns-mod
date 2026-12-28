package cz.lootcompass;

import java.util.List;
import java.util.UUID;

/** Private per-pickup publication state. Only Upload crosses the network. */
final class BossShare {
    static final long MAX_AGE=30L*86_400_000;
    private final String id;
    private final String owner;
    private Boolean details;
    private boolean anonymous;
    boolean shared;
    transient boolean busy;
    transient String error;

    BossShare(String owner) {
        this.owner=owner;
        id=UUID.randomUUID().toString().replace("-","");
    }

    record Upload(String kind,String route,String id,long at,int items,boolean anonymous,List<Book.Drop> drops) {}

    boolean belongsTo(String alias) {return alias!=null && !alias.isEmpty() && alias.equals(owner);}
    boolean eligible(Book.Report run,Book book,String alias,long now) {
        return !shared && !busy && run.boss()==this && belongsTo(alias) && book.choseSharing(alias)
                && run.time()>=now-MAX_AGE && run.total()==1 && run.done()==1 && !run.loot().isEmpty();
    }
    boolean anonymous(boolean setting) {return anonymous || (!shared && setting);}
    boolean details(boolean setting) {return shared?Boolean.TRUE.equals(details):setting && !Boolean.FALSE.equals(details);}

    // A retry can narrow disclosure but cannot reveal a name or add previously withheld items.
    Upload prepare(Book.Report run,Book book,String alias,long now,boolean automatic) {
        if (!eligible(run,book,alias,now) || (automatic && !book.publishAutomatically(alias))) return null;
        anonymous=anonymous(book.anonymousShare);
        var rows=details(book.sharesDrops(alias))?Community.publicDrops(run):null;
        details=rows!=null;
        error=null;
        return new Upload("boss-loot","wither-boss",id,run.time(),Community.publicCount(run),anonymous,rows);
    }
    void complete(String state) {
        busy=false;
        shared="shared".equals(state);
        if (!shared) error=switch (state) {
            case "auth" -> "Sign in again";
            case "conflict" -> "Check web history";
            case "offline" -> "Tracker offline";
            case null,default -> "Upload failed";
        };
    }
}
