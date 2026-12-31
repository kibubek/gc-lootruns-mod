package cz.lootcompass;

import net.minecraft.core.BlockPos;

final class FrostChecks {
    static final String ELSA="[Grandfather Elsa] Frost chills down your spine as Grandfather Elsa appears at 555, 72, -339 in Snowy Land.";
    static final String TREE="[Christmas Tree] Christmas tree appeared at 814, 70, -594 in Snowy Land go there and collected the christmas presents";
    static final String PINE="[Pine monster] Weird pine tree named Pine Monster appeared at 279, 102, -570 in Snowy Land.";
    static final String NICHOLAS="[Saint Nicholas] Merry Christmas! Visit Saint Nicholas for special holiday deals at 535, 127, -488 in Snowy Land.";
    static void run() {
        var time=1234567L;
        assert Frost.parse("§9"+ELSA,time).equals(new Frost.Announcement("frost","elsa",555,72,-339,time));
        assert Frost.parse(TREE,time).equals(new Frost.Announcement("frost","tree",814,70,-594,time));
        assert Frost.parse(PINE,time).equals(new Frost.Announcement("frost","pine",279,102,-570,time));
        assert Frost.parse(NICHOLAS,time).equals(new Frost.Announcement("frost","nicholas",535,127,-488,time));
        assert Frost.parse("<Player> "+ELSA,time)==null;
        assert Frost.parse("[CZE] User "+PINE,time)==null;
        assert Frost.parse(ELSA+" extra words",time)==null;
        assert Frost.parse(PINE.replace("279","2999999999"),time)==null;
        assert Frost.parse(TREE.replace("70","320"),time)==null;
        assert Frost.parse(ELSA.replace("Snowy Land","Other World"),time)==null;
        var spawn=new Frost.Event("elsa",555,72,-339,time,null);
        var pos=new BlockPos(555,72,-339);
        var reward="[Christmas Warden Boss] Reward \n-> 🎁 20 Christmas Tickets\n-> ⛃ 5000 crowns";
        assert Frost.reward(reward,spawn,pos);
        assert Frost.reward(reward.replace("Christmas Warden","Pine Monster"),
                new Frost.Event("pine",555,72,-339,time,null),pos);
        assert !Frost.reward(reward.replace("Christmas Warden","Pine Monster"),spawn,pos);
        assert !Frost.reward(reward,spawn,null);
        assert !Frost.reward(reward,spawn,pos.east(60));
        assert !Frost.reward("[Christmas Warden Boss] Quest is available again.",spawn,pos);
        assert !Frost.reward("player "+reward,spawn,pos);
        assert !Frost.reward(reward,new Frost.Event("nicholas",555,72,-339,time,null),pos);
        assert !Frost.reward(reward,new Frost.Event("elsa",555,72,-339,time,time+1),pos);
        System.out.println("OK: Frost announcements with exact signed coordinates and nearby reward checks");
    }
}
