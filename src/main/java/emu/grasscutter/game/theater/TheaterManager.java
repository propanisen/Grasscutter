package emu.grasscutter.game.theater;

import static emu.grasscutter.config.Configuration.GAME_INFO;
import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.dungeon.DungeonData;
import emu.grasscutter.data.excels.theater.RoleCombatAvatarConfigData;
import emu.grasscutter.data.excels.theater.RoleCombatBuffData;
import emu.grasscutter.data.excels.theater.RoleCombatBuildData;
import emu.grasscutter.data.excels.theater.RoleCombatDifficultyData;
import emu.grasscutter.data.excels.theater.RoleCombatFightRuleData;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.dungeons.DungeonEndStats;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.player.BasePlayerManager;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.TeamAbilityToggle;
import emu.grasscutter.game.player.WidgetPetHelper;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.game.quest.QuestManager;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.theater.TheaterSeasons.Season;
import emu.grasscutter.net.proto.GrantReasonOuterClass.GrantReason;
import emu.grasscutter.net.proto.NBMAFDLIACAOuterClass.NBMAFDLIACA;
import emu.grasscutter.net.proto.RoleCombatActResultOuterClass.RoleCombatActResult;
import emu.grasscutter.net.proto.RoleCombatDataOuterClass.*;
import emu.grasscutter.net.proto.RoleCombatReviewRspOuterClass.RoleCombatReviewRsp;
import emu.grasscutter.net.proto.RoleCombatScheduleDetailOuterClass.RoleCombatScheduleDetail;
import emu.grasscutter.net.proto.Uint32PairOuterClass.Uint32Pair;
import emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType;
import emu.grasscutter.net.proto.RoleCombatSettleInfo._RoleCombatSettleInfo;
import emu.grasscutter.scripts.data.SceneGadget;
import emu.grasscutter.server.packet.send.PacketAvatarAddNotify;
import emu.grasscutter.server.packet.send.PacketAvatarDelNotify;
import emu.grasscutter.server.packet.send.PacketRoleCombatDataNotify;
import emu.grasscutter.server.packet.send.PacketRoleCombatScheduleDetailNotify;
import emu.grasscutter.server.packet.send.PacketSceneEntityAppearNotify;
import emu.grasscutter.server.packet.send.PacketSceneEntityDisappearNotify;
import emu.grasscutter.server.packet.send.PacketServerGlobalValueChangeNotify;
import emu.grasscutter.utils.ServerClock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;
import lombok.Getter;

/** The Imaginarium Theater: troupe, acts and stage of one player. */
public final class TheaterManager extends BasePlayerManager {
    /** The dungeons of the three stages. */
    private static final int FIRST_STAGE_DUNGEON = 149;

    /** Where the player comes out when leaving through the menu. */
    private static final int LIBRARY_DOOR = 2;

    /** The key at the edge of the stage that opens the page of the act: its look and its prompt. */
    private static final Set<Integer> KEYS = Set.of(70350513, 70350507);

    /** Fantastical Flowers for a target, as the client's result page shows them. */
    private static final int TARGET_COINS = 20;

    /** What stands on every stage beside the key: the scenery and the invisible walls. */
    private static final Set<Integer> STAGE_GADGETS = Set.of(70350509, 70350520, 70350538);

    private static final int ROOM_SCENE = 48000;
    private static final int WOLFY_QUEST = 70678;

    /** The first step waits for the second one; no data says what starts them. */
    private static final List<Integer> WOLFY_QUEST_STEPS = List.of(7067801, 7067802);

    /** Wolfy brings the case for the Lunar Arcana cards; no data says what starts it. */
    private static final int CARD_CASE_QUEST = 70687;

    private static final int CARD_CASE_STEP = 7068701;
    private static final int VISIONARY_LEVEL = 4;
    private static final int MAGIC_BOOK = 70350506;
    private static final String CARD_CASE_UNLOCK = "SGV_TarotCardBook_Unlock";

    private static final int FIGHT_DELAY = 2;
    private static final int AFTER_FIGHT_DELAY = 3;

    /** How many Lunar Arcana cards there are. */
    private static final int ARCANA_CARDS = 22;

    private static final String TEAM_VIGOR = "SGV_RoleCombat_TeamStaminaCount";

    /** Life, attack, defence and mastery for every blessing level. */
    private static final String LEVEL_GROUP = "ActivityAbility_RoleCombat_BlessingRestrain";

    /** The same once more for the special guests of a season. */
    private static final String GUEST_GROUP = "ActivityAbility_RoleCombat_BlessingRestrain_Special";

    private static final int LEVEL_LIFE = 800;

    /** Life, attack and defence for the opening characters of a season, everywhere. */
    private static final String OPENING_GROUP = "ActivityAbility_RoleCombat_OutsiderBuff_01";

    private static final String BLESSING_LEVEL = "SGV_RoleCombat_Blessing_TotalLevel";
    private static final String ENHANCEMENTS = "SGV_RoleCombat_Blessing_Amount";

    private TheaterFight fight;

    /** Opening characters lent to a player who does not own them. */
    private final Map<Integer, Avatar> lent = new LinkedHashMap<>();

    /** The fighters are chosen and have the effects of the run. */
    private boolean onStage;

    /** Team abilities of the blessings while the player is on the stage. */
    private List<String> blessings = List.of();

    public TheaterManager(Player player) {
        super(player);
        this.guests = new TheaterGuests(player);
    }

    @Getter private final TheaterGuests guests;

    /** Whether the scene is one of the three stages. */
    public static boolean isStage(int sceneId) {
        return sceneId >= 48001 && sceneId <= 48003;
    }

    /**
     * The stage's script lists the objects of all kinds of acts at once, also the cannon, the
     * danger area and the target to protect.
     */
    public static boolean isOnStage(SceneGadget gadget) {
        return isKey(gadget) || STAGE_GADGETS.contains(gadget.gadget_id);
    }

    /** A second key is listed in the middle of the stage, where the enemies come. */
    private static boolean isKey(SceneGadget gadget) {
        return KEYS.contains(gadget.gadget_id) && gadget.pos.getZ() < -5;
    }

    /** The season that is played now; null when the tables are missing. */
    public static Season season() {
        var options = GAME_OPTIONS.theater;
        return TheaterSeasons.at(
                LocalDateTime.now(ServerClock.zone()),
                GameData.getRoleCombatScheduleDataMap().keySet(),
                options.season,
                options.monthly);
    }

    static RoleCombatAvatarConfigData lineUp(Season season) {
        var schedule = GameData.getRoleCombatScheduleDataMap().get(season.scheduleId());
        return schedule == null
                ? null
                : GameData.getRoleCombatAvatarConfigDataMap().get(schedule.getAvatarConfigId());
    }

    /**
     * The run of the current season; an older one no longer counts, and a finished one only until
     * the stage is left, as its last act can still be played again.
     */
    public TheaterRun run() {
        var run = this.player.getTheaterRun();
        var season = season();
        if (run != null && run.isFinished() && !isStage(this.player.getSceneId())) return null;
        return run != null && season != null && run.getScheduleId() == season.scheduleId()
                ? run
                : null;
    }

    /** Starts a run with the chosen troupe and opens the stage. */
    public boolean start(
            int difficultyId,
            List<Integer> avatarIds,
            List<Integer> trialIds,
            List<Integer> guestIds) {
        var season = season();
        if (season == null) return false;
        var schedule = GameData.getRoleCombatScheduleDataMap().get(season.scheduleId());
        var difficulty = GameData.getRoleCombatDifficultyDataMap().get(difficultyId);
        var lineUp = GameData.getRoleCombatAvatarConfigDataMap().get(schedule.getAvatarConfigId());
        if (difficulty == null
                || lineUp == null
                || !schedule.getDifficultyIdList().contains(difficultyId)) return false;

        var opening = new ArrayList<Integer>();
        var cast = new ArrayList<Integer>();
        for (int id : avatarIds.stream().distinct().toList()) {
            if (this.player.getAvatars().getAvatarById(id) == null) continue;
            (lineUp.getBuffAvatarList().contains(id) ? opening : cast).add(id);
        }
        var lent = new LinkedHashMap<Integer, Integer>();
        for (int i = 0; i < lineUp.getTrialAvatarList().size(); i++) {
            int trialId = lineUp.getTrialAvatarList().get(i);
            int id = lineUp.getBuffAvatarList().get(i);
            if (!trialIds.contains(trialId) || opening.contains(id)) continue;
            opening.add(id);
            lent.put(id, trialId);
        }
        int guest = guestIds.isEmpty() ? 0 : guestIds.get(0);
        int friendId = opening.contains(guest) ? 0 : this.guests.ownerOf(guest, season);
        if (friendId != 0) {
            cast.remove((Integer) guest);
            cast.add(guest);
        }
        int extra = Math.max(0, cast.size() - difficulty.getMinCast());
        if (difficulty.getMaxExtraCast() > 0) extra = Math.min(extra, difficulty.getMaxExtraCast());
        var run =
                new TheaterRun(
                        season.scheduleId(),
                        difficultyId,
                        difficulty.getActCount(),
                        difficulty.getStartCoins() + extra * difficulty.getExtraCastCoins(),
                        difficulty.getEventResets(),
                        opening,
                        cast);
        lent.forEach((id, trialId) -> run.member(id).setTrialId(trialId));
        if (friendId != 0) run.member(guest).setFriendId(friendId);
        run.setGuests(new ArrayList<>(lineUp.getInviteAvatarList()));
        run.setBlessingLevel(extra * difficulty.getExtraCastLevels());
        if (!this.drawAct(run)) return false;
        run.setArcanas(drawArcanas(difficulty));
        if (friendId != 0) {
            this.record().getInvitedFrom().add(friendId);
            this.guests.support(run);
        }
        this.lent.clear();
        this.player.setTheaterRun(run);
        this.player.save();
        return this.resume();
    }

    /** Opens the stage for the act the run has reached. */
    public boolean resume() {
        var run = this.run();
        if (run == null || run.isFinished()) return false;
        this.closeResult(run);
        if (run.isChoosing()) run.endChoosing();
        this.player.save();
        this.sendData();
        return this.player
                .getServer()
                .getDungeonSystem()
                .enterDungeon(this.player, LIBRARY_DOOR, FIRST_STAGE_DUNGEON, true);
    }

    /** Left the result page without a choice: the first one offered joins. */
    private void closeResult(TheaterRun run) {
        if (!run.isSettling() || run.isFinished()) return;
        if (!run.getCandidates().isEmpty()) run.join(run.getCandidates().get(0));
        this.nextAct(run);
    }

    /** Tells the client about the run, or that there is none. */
    public void onLogin() {
        // Toy Medals were mistaken for the phlogiston limit, so older accounts hold 10000 of them.
        if (!this.player.getTheaterRecord().isMedalsReset()) {
            this.player.getTheaterRecord().setMedalsReset(true);
            this.player.setToyMedals(0);
        }
        var run = this.run();
        if (run != null) {
            if (run.isArcana() && !run.isSettling()) run.endArcana();
            this.closeResult(run);
        }
        // During a run the client does not ask for the season itself.
        if (run != null && season() != null) this.sendDetail(true);
        this.sendData();
    }

    /** The result page's "start again": the act that was just won, from the key on. */
    public boolean restartAct() {
        var run = this.run();
        if (run == null || !run.restartAct()) return false;
        this.player.save();
        return this.resume();
    }

    /** Lets the enemies of the act come, shortly after the page has closed. */
    public void startFight() {
        if (this.fight != null && this.fight.isRunning()) return;
        var run = this.run();
        if (run == null || run.isSettling() || run.isChoosing()) return;
        var scene = this.player.getScene();
        var next =
                new TheaterFight(
                        this.player,
                        GameData.getRoleCombatLevelDataMap().get(run.playedLevelId()),
                        monsterLevel(run),
                        won -> this.later(AFTER_FIGHT_DELAY, () -> this.endFight(won)));
        this.fight = next;
        this.later(
                FIGHT_DELAY,
                () -> {
                    if (this.player.getScene() != scene) return;
                    this.showKey(false);
                    if (next.start()) return;
                    Grasscutter.getLogger()
                            .warn("Theater: no enemies for fight {}", run.playedLevelId());
                    this.showKey(true);
                });
    }

    /** An ability of the client has seen something an extra target asks for. */
    public void count(String call, int kind) {
        if (this.fight != null) this.fight.count(call, kind);
    }

    /** Ends the run early; returns it, or null when there was none. */
    public TheaterRun giveUp() {
        var run = this.run();
        if (run == null) return null;
        this.player.setTheaterRun(null);
        this.count(run);
        this.player.save();
        if (this.fight != null) this.fight.lose();
        this.sendData();
        return run;
    }

    /** The player goes to another scene: the own team comes back, a finished run is over. */
    public void onLeaveStage() {
        this.player.getTeamManager().cleanTemporaryTeam();
        this.setBlessings(false);
        this.takeBackLent();
        var run = this.run();
        if (run == null) return;
        if (!run.isFinished()) {
            // An Arcana challenge can be left at any time and played later.
            if (run.isArcana() && !run.isSettling()) {
                run.endArcana();
                this.player.save();
            } else if (!run.isSettling()) return;
            this.closeResult(run);
            this.sendData();
            return;
        }
        this.player.setTheaterRun(null);
        this.player.save();
        this.sendData();
    }

    /** The whole team has fallen; true when that ended an act of the theater. */
    public boolean onTeamDefeated() {
        if (this.fight == null || !this.fight.isRunning()) return false;
        this.fight.lose();
        return true;
    }

    /** The act is won: the result page with the targets and the characters that can join. */
    public TheaterResult settleAct(DungeonData dungeon, DungeonEndStats stats) {
        var run = this.run();
        if (run == null || run.isSettling() || this.fight == null) return null;
        var info =
                _RoleCombatSettleInfo.newBuilder()
                        .setDifficultyId(run.getDifficultyId())
                        .setUseTime(this.fight.getSeconds());
        run.getFighters().forEach(id -> info.addFighterGuidList(this.guid(id)));

        int targets = 0;
        boolean star = false;
        var level = GameData.getRoleCombatLevelDataMap().get(run.playedLevelId());
        for (int id : level.getTargetIds()) {
            var target = GameData.getRoleCombatExtraLevelTargetDataMap().get(id);
            boolean reached = target != null && this.fight.isReached(target);
            if (reached) targets += TARGET_COINS;
            star |= reached && target.isStar();
            info.addTargetList(
                    RoleCombatLevelTarget.newBuilder()
                            .setTargetId(id)
                            .setIsFinish(reached)
                            .setCoin(TARGET_COINS));
        }

        var events = this.events(run);
        run.winAct(events.actCoins(coins(run), targets), star, this.fight.getSeconds(), this.fight.scores());
        if (!run.isArcana())
            emu.grasscutter.game.battlepass.BattlePassSystem.count(
                    this.player,
                    emu.grasscutter.game.props.WatcherTriggerType.TRIGGER_ROLE_COMBAT_FINISH_ROUND,
                    run.getWonLevels().size(),
                    1);
        if (run.isArcana()) {
            info.setNoCandidateReason(NBMAFDLIACA.NBMAFDLIACA_CANDIDATE_AVATAR_NUM_ZERO);
        } else if (!run.isFinished()) {
            run.offer(events.offered(), ThreadLocalRandom.current()::nextInt);
            run.getCandidates().forEach(id -> info.addCandidateGuidList(this.guid(id)));
        } else {
            info.setIsLastAct(true);
            this.count(run);
            this.drawTarotCard(run);
        }
        if (run.getCandidates().isEmpty() && !run.isArcana())
            info.setNoCandidateReason(NBMAFDLIACA.NBMAFDLIACA_ALL_AVATAR_SELECTED);
        info.setCoinNum(run.getCoin());
        // Without a choice the client goes straight to the events of the next act.
        if (run.getCandidates().isEmpty() && !run.isArcana() && !run.isFinished()) {
            run.moveOn();
            this.drawAct(run);
            this.events(run).draw();
        }
        this.player.save();
        this.healTeam();
        this.sendData();
        return new TheaterResult(dungeon, stats, info.build());
    }

    /**
     * After the first performance Wolfy tells about the medals, and then keeps the shop. After the
     * Visionary mode he brings the case for the Lunar Arcana cards.
     */
    public void onRoomEntered() {
        if (this.player.getSceneId() != ROOM_SCENE) return;
        this.showCardCase();
        if (!QuestManager.isQuestingActive()) return;
        var record = this.player.getTheaterRecord();
        if (record.getBestActEver() > 0) this.startQuest(WOLFY_QUEST, WOLFY_QUEST_STEPS);
        if (record.getFinishedLevels().contains(VISIONARY_LEVEL))
            this.startQuest(CARD_CASE_QUEST, List.of(CARD_CASE_STEP));
    }

    private void startQuest(int mainId, List<Integer> steps) {
        var quests = this.player.getQuestManager();
        if (quests.getMainQuestById(mainId) == null) steps.forEach(quests::addQuest);
    }

    public void onQuestFinished(int subId) {
        if (subId == CARD_CASE_STEP) this.showCardCase();
    }

    /** The magic book has a button for the card case once Wolfy has brought it. */
    private void showCardCase() {
        var quest = this.player.getQuestManager().getQuestById(CARD_CASE_STEP);
        var scene = this.player.getScene();
        if (quest == null
                || quest.getState() != QuestState.QUEST_STATE_FINISHED
                || scene == null
                || scene.getId() != ROOM_SCENE) return;
        for (var entity : List.copyOf(scene.getEntities().values())) {
            if (!(entity instanceof EntityGadget book) || book.getGadgetId() != MAGIC_BOOK) continue;
            book.setServerGlobalValue(CARD_CASE_UNLOCK, 1);
            // The button only looks at the value while the book appears.
            this.player.sendPacket(
                    new PacketSceneEntityDisappearNotify(book, VisionType.VisionType_VISION_REFRESH));
            this.player.sendPacket(
                    new PacketSceneEntityAppearNotify(book, VisionType.VisionType_VISION_REFRESH, 0));
        }
    }

    private void count(TheaterRun run) {
        var difficulty = difficulty(run);
        this.record().add(run, difficulty.getDifficultyLevel());
        this.guests.support(run);
        this.review(run);
    }

    private void review(TheaterRun run) {
        var review = new TheaterReview(run);
        for (var member : run.getMembers()) {
            var shown = new TheaterReview.ReviewedMember();
            shown.avatarId = member.getAvatarId();
            shown.type = type(member).getNumber();
            var avatar =
                    member.getTrialId() == 0 && member.getFriendId() == 0
                            ? this.player.getAvatars().getAvatarById(member.getAvatarId())
                            : this.lent.get(member.getAvatarId());
            if (avatar != null) {
                shown.costume = avatar.getCostume();
                shown.element = avatar.getSkillDepot().getElementType().getValue();
            }
            review.members.add(shown);
        }
        this.record().review(review);
    }

    /** The best run of every season, for the page of the past performances. */
    public RoleCombatReviewRsp reviews() {
        var record = this.record();
        var rsp = RoleCombatReviewRsp.newBuilder();
        for (var review : record.getReviews()) {
            var season =
                    RoleCombatReviewRsp.Season.newBuilder()
                            .setBrief(
                                    RoleCombatReviewRsp.Season.Brief.newBuilder()
                                            .setScheduleId(review.getScheduleId())
                                            .setAct(review.getAct())
                                            .setDifficultyId(review.getDifficultyId()))
                            .addAllStarActList(review.getStarActs())
                            .setUsedCoin(review.getUsedCoin())
                            .setUseTime(review.getSeconds())
                            .setGuestSupportCount(record.supports(review.getScheduleId()).size());
            if (review.getTarotCard() != 0) season.addTarotCardList(review.getTarotCard());
            for (var arcana : review.getArcanas())
                season.addLevelList(
                        RoleCombatLevel.newBuilder()
                                .setLevelId(arcana.getLevelId())
                                .setTarotCardId(arcana.getCard())
                                .setIsStar(arcana.isStar())
                                .setIsFinish(true));
            for (var member : review.getMembers())
                season.addAvatarList(
                        RoleCombatReviewRsp.Season.Avatar.newBuilder()
                                .setAvatarId(member.getAvatarId())
                                .setAvatarElementType(member.getElement())
                                .setAvatarTypeValue(member.getType())
                                .setCostumeId(member.getCostume()));
            rsp.addSeasonList(season);
        }
        return rsp.build();
    }

    private static RoleCombatAvatarType type(TheaterRun.Member member) {
        if (member.getFriendId() != 0) return RoleCombatAvatarType.RoleCombatAvatarType_RENT_MIRROR;
        return member.getTrialId() != 0
                ? RoleCombatAvatarType.RoleCombatAvatarType_TRIAL_MIRROR
                : RoleCombatAvatarType.RoleCombatAvatarType_FORMAL_MIRROR;
    }

    /**
     * With all Arcana challenges and all acts one of the challenges' cards is drawn, once a season.
     * The original lets the player choose; what opens that page is not known.
     */
    private void drawTarotCard(TheaterRun run) {
        var won = run.wonArcanaList();
        if (won.isEmpty() || won.size() < run.getArcanas().size()) return;
        int card = won.get(ThreadLocalRandom.current().nextInt(won.size())).getCard();
        if (this.record().drawTarotCard(card)) this.sendDetail(true);
    }

    /** The record of the current season. */
    private TheaterRecord record() {
        var record = this.player.getTheaterRecord();
        var season = season();
        if (season != null) record.setSeason(season.scheduleId());
        return record;
    }

    /** What the last page after the final act shows; null while the run goes on. */
    public RoleCombatActResult finalResult() {
        var run = this.run();
        if (run == null || !run.isFinished()) return null;
        var result =
                RoleCombatActResult.newBuilder()
                        .setDifficultyId(run.getDifficultyId())
                        .setUseTime(run.totalSeconds())
                        .setUsedCoin(run.getUsedCoin())
                        .addAllStarList(run.starActs());
        // A run from before the casts were kept has fewer of them than acts.
        int act = run.getWonLevels().size() - run.getCasts().size();
        for (var cast : run.getCasts())
            result.addCastList(
                    RoleCombatActResult.Cast.newBuilder()
                            .setAct(++act)
                            .addAllAvatarIdList(cast.getAvatars()));
        for (var arcana : run.wonArcanaList()) {
            var level =
                    RoleCombatLevel.newBuilder()
                            .setLevelId(arcana.getLevelId())
                            .setTarotCardId(arcana.getCard())
                            .setIsStar(arcana.isStar())
                            .setIsFinish(true);
            if (arcana.getCast() != null)
                level.addAllAvatarIdList(arcana.getCast().getAvatars());
            result.addLevelList(level);
        }
        var casts = run.allCasts();
        casts.stream()
                .min(Comparator.comparingInt(TheaterRun.Cast::getSeconds))
                .ifPresent(c -> result.addAllFastestTeamList(c.getAvatars()));
        result.setAvatarCount(
                (int) casts.stream().flatMap(c -> c.getAvatars().stream()).distinct().count());
        var dealt = run.best(TheaterRun.Cast::getDealt);
        if (dealt != null) result.setMostDamage(pair(dealt));
        var kills = run.best(TheaterRun.Cast::getKills);
        if (kills != null) result.setMostKills(pair(kills));
        var taken = run.best(TheaterRun.Cast::getTaken);
        if (taken != null) result.setMostDamageTaken(pair(taken));
        return result.build();
    }

    private static Uint32Pair pair(Map.Entry<Integer, Integer> entry) {
        return Uint32Pair.newBuilder().setKey(entry.getKey()).setValue(entry.getValue()).build();
    }

    public boolean takeActRewards(List<Integer> acts, List<Integer> arcanas) {
        return this.sendDetail(
                TheaterRewards.takeActs(this.player, this.record(), acts)
                        | TheaterRewards.takeArcanas(this.player, this.record(), arcanas));
    }

    public boolean takeFirstActRewards(List<Integer> acts, List<Integer> arcanas) {
        return this.sendDetail(
                TheaterRewards.takeFirstActs(this.player, this.record(), acts)
                        | TheaterRewards.takeFirstArcanas(this.player, this.record(), arcanas));
    }

    public boolean takeStarRewards(List<Integer> stars) {
        return this.sendDetail(TheaterRewards.takeStars(this.player, this.record(), stars));
    }

    private boolean sendDetail(boolean changed) {
        if (changed)
            this.player.sendPacket(new PacketRoleCombatScheduleDetailNotify(this.detail(false)));
        return changed;
    }

    /** The season as the entrance page shows it; null when there is none. */
    public RoleCombatScheduleDetail detail(boolean firstTime) {
        var season = season();
        if (season == null) return null;
        var run = this.run();
        var record = this.record();
        var detail =
                RoleCombatScheduleDetail.newBuilder()
                        .setCurScheduleId(season.scheduleId())
                        .setIsFirstInteract(firstTime)
                        .setScheduleStartTime(unixTime(season.start()))
                        .setNextScheduleChangeTime(unixTime(season.end()))
                        .setBestAct(record.getBestAct())
                        .addAllTakenActList(record.getTakenActs())
                        .addAllFinishedLevelList(record.getFinishedLevels())
                        .addAllStarActList(record.getStarActs())
                        .addAllGuestAvatarList(record.getGuestAvatars())
                        .setReviewCount(record.getReviews().size())
                        .addAllTakenStarList(record.getTakenStars())
                        .setBestActEver(record.getBestActEver());
        if (run != null) detail.setDifficultyId(run.getDifficultyId()).setCurRound(run.getAct());
        for (int act : record.getTakenFirstActs())
            detail.addTakenFirstActList(Uint32Pair.newBuilder().setKey(act).setValue(1));
        detail.setBestArcana(record.getBestArcanas())
                .setBestArcanaEver(record.getBestArcanasEver())
                .addAllTakenArcanaList(record.getTakenArcanas());
        record.getTarotCards()
                .forEach((card, count) ->
                        detail.addTarotCardList(Uint32Pair.newBuilder().setKey(card).setValue(count)));
        for (int count : record.getTakenFirstArcanas())
            detail.addTakenFirstArcanaList(Uint32Pair.newBuilder().setKey(count).setValue(1));
        return detail.build();
    }

    private static int unixTime(LocalDateTime time) {
        return (int) time.atZone(ServerClock.zone()).toEpochSecond();
    }

    /** Lets the offered character at this place, from 0, join; returns its guid or 0. */
    public long join(int index) {
        var run = this.run();
        if (run == null || !run.isSettling()) return 0;
        if (index < 0 || index >= run.getCandidates().size()) return 0;
        int avatarId = run.getCandidates().get(index);
        run.join(avatarId);
        this.nextAct(run);
        this.sendData();
        return this.guid(avatarId);
    }

    private static int coins(TheaterRun run) {
        return GameData.getRoleCombatLevelDataMap().get(run.playedLevelId()).getCoin();
    }

    private static RoleCombatCurLevel.Builder level(TheaterRun run) {
        return RoleCombatCurLevel.newBuilder().setLevelId(run.playedLevelId()).setCoin(coins(run));
    }

    private static RoleCombatDifficultyData difficulty(TheaterRun run) {
        return GameData.getRoleCombatDifficultyDataMap().get(run.getDifficultyId());
    }

    private TheaterEvents events(TheaterRun run) {
        var difficulty = difficulty(run);
        return new TheaterEvents(
                run,
                difficulty.getCandidateCount(),
                difficulty.getBuildGroups(),
                this::elementTag,
                ThreadLocalRandom.current());
    }

    /** Companion events name the elements 2 (Pyro) to 8 (Geo). */
    private int elementTag(int avatarId) {
        var avatar = this.avatar(avatarId);
        if (avatar == null) return 0;
        int element = avatar.getSkillDepot().getElementType().getValue();
        return switch (element) {
            case 1, 2, 3, 4, 5 -> element + 1;
            case 7, 8 -> element;
            default -> 0;
        };
    }

    /** Shows the events between two acts, or draws new ones when the player resets them. */
    public boolean showEvents(boolean reset) {
        var run = this.run();
        if (run == null) return false;
        this.closeResult(run);
        if (!run.isChoosing()) return false;
        // After an Arcana challenge the events of the act are still there.
        boolean done = !reset || run.useReset();
        if (reset ? done : run.getEvents().isEmpty()) this.events(run).draw();
        this.player.save();
        this.sendData();
        return done;
    }

    /** Opens an event; the first one is the fight and leads onto the stage. */
    public boolean openEvent(int index) {
        var run = this.run();
        if (run == null || !run.isShowingEvents()) return false;
        this.closeResult(run);
        // The Arcana challenges lie in front of the other events.
        var arcanas = arcanaEvents(run);
        if (index < arcanas.size())
            return run.startArcana(arcanas.get(index)) && this.resume();
        index -= arcanas.size();
        if (index == 0) return run.getOpenEvent() < 0 && this.resume();
        if (!this.events(run).open(index)) return false;
        this.player.save();
        this.sendData();
        return true;
    }

    /** Other cards for the open event. */
    public boolean redrawCards() {
        var run = this.run();
        if (run == null || !this.events(run).redraw()) return false;
        this.player.save();
        this.sendData();
        return true;
    }

    /** Takes a card of the open event; null when there is no such card. */
    public RoleCombatCard takeCard(int index) {
        var run = this.run();
        if (run == null) return null;
        var card = this.events(run).take(index);
        if (card == null) return null;
        this.player.save();
        this.sendData();
        return this.card(card[0], card[1]);
    }

    private RoleCombatCard card(int kind, int id) {
        var card = RoleCombatCard.newBuilder().setKindValue(kind);
        if (kind == TheaterEvents.COMPANION) card.setAvatarGuid(this.guid(id));
        else card.setCardId(id);
        return card.build();
    }

    /** The client only asks for the events while the list is empty, so these come with them. */
    private static List<TheaterRun.Arcana> arcanaEvents(TheaterRun run) {
        return run.isShowingEvents() && !run.getEvents().isEmpty() ? run.openArcanas() : List.of();
    }

    private RoleCombatEventInfo eventInfo(TheaterRun run) {
        var info =
                RoleCombatEventInfo.newBuilder()
                        .setChosenIndex(
                                run.getOpenEvent() < 0
                                        ? -1
                                        : run.getOpenEvent() + arcanaEvents(run).size())
                        .setResetCount(run.getResets());
        run.getBlessings()
                .forEach(id -> info.addSelectedCardList(this.card(TheaterEvents.BLESSING, id)));
        run.getMysteries()
                .forEach(id -> info.addSelectedCardList(this.card(TheaterEvents.MYSTERY, id)));
        run.getBuilds()
                .forEach(id -> info.addSelectedCardList(this.card(TheaterEvents.BUILD, id)));
        for (var arcana : arcanaEvents(run)) {
            var fight = GameData.getRoleCombatLevelDataMap().get(arcana.getLevelId());
            info.addEventList(
                    RoleCombatEvent.newBuilder()
                            .setKindValue(TheaterEvents.FIGHT)
                            .setIsArcana(true)
                            .addCardList(this.card(TheaterEvents.FIGHT, arcana.getLevelId()))
                            .setDetail(
                                    RoleCombatEventDetail.newBuilder()
                                            .setCardCount(1)
                                            .addLevelList(
                                                    RoleCombatCurLevel.newBuilder()
                                                            .setLevelId(arcana.getLevelId())
                                                            .setCoin(fight.getCoin()))));
        }
        for (var event : run.getEvents()) {
            var detail = RoleCombatEventDetail.newBuilder().setCardCount(event.getCount());
            var shown =
                    RoleCombatEvent.newBuilder()
                            .setKindValue(event.getKind())
                            .setSubKind(event.getSubKind())
                            .setCost(event.getCost())
                            .setRedrawCount(event.getRedraws());
            if (event.getKind() == TheaterEvents.FIGHT) {
                detail.addLevelList(
                        RoleCombatCurLevel.newBuilder()
                                .setLevelId(run.getLevelId())
                                .setCoin(
                                        GameData.getRoleCombatLevelDataMap()
                                                .get(run.getLevelId())
                                                .getCoin()));
                shown.addCardList(this.card(TheaterEvents.FIGHT, run.getLevelId()));
            }
            shown.setDetail(detail);
            if (event.getTag() != 0) shown.addTagList(event.getTag());
            event.getCards().forEach(id -> shown.addCardList(this.card(event.getKind(), id)));
            info.addEventList(shown);
        }
        return info.build();
    }

    /** Puts the abilities of the run's blessings on the team, or takes them off again. */
    private void setBlessings(boolean on) {
        if (!on) {
            TeamAbilityToggle.set(this.player, this.blessings, false, false);
            this.blessings = List.of();
            this.onStage = false;
            this.player.getAvatars().forEach(Avatar::recalcStats);
            this.lent.values().forEach(Avatar::recalcStats);
            return;
        }
        var run = this.run();
        this.blessings =
                blessingGroups(run)
                        .flatMap(g -> WidgetPetHelper.abilitiesOf(g).stream())
                        .distinct()
                        .toList();
        if (this.blessings.isEmpty()) return;
        TeamAbilityToggle.set(this.player, this.blessings, true);
        var team = this.player.getTeamManager().getEntity();
        blessingValues(run)
                .forEach(
                        (name, value) ->
                                this.player.sendPacket(
                                        new PacketServerGlobalValueChangeNotify(
                                                team, name, value)));
    }

    /** What a character gets from the season, and as a fighter from the run. */
    public List<String> abilitiesOf(int avatarId) {
        var groups = new ArrayList<String>();
        var season = season();
        var schedule =
                season == null
                        ? null
                        : GameData.getRoleCombatScheduleDataMap().get(season.scheduleId());
        var lineUp =
                schedule == null
                        ? null
                        : GameData.getRoleCombatAvatarConfigDataMap()
                                .get(schedule.getAvatarConfigId());
        if (lineUp != null && lineUp.getBuffAvatarList().contains(avatarId))
            groups.add(OPENING_GROUP);
        if (this.isFighter(avatarId)) {
            var run = this.player.getTheaterRun();
            if (run.getBlessingLevel() > 0 && run.getGuests().contains(avatarId))
                groups.add(GUEST_GROUP);
            run.getActEffects().stream()
                    .map(GameData.getRoleCombatChanceEffectDataMap()::get)
                    .filter(e -> e != null && e.getEffectType().endsWith("PLAYER_ABILITY_GROUP"))
                    .forEach(e -> groups.add(e.getParams().get(0)));
        }
        return groups.stream()
                .flatMap(g -> WidgetPetHelper.abilitiesOf(g).stream())
                .toList();
    }

    /** The other values of the blessing level are added by the client. */
    public float extraLife(int avatarId) {
        if (!this.isFighter(avatarId)) return 0;
        var run = this.player.getTheaterRun();
        return LEVEL_LIFE * run.getBlessingLevel() * (run.getGuests().contains(avatarId) ? 2 : 1);
    }

    private boolean isFighter(int avatarId) {
        var run = this.player.getTheaterRun();
        return this.onStage && run != null && run.getFighters().contains(avatarId);
    }

    private static Stream<RoleCombatBuildData> builds(TheaterRun run) {
        return run.getBuilds().stream()
                .map(GameData.getRoleCombatBuildDataMap()::get)
                .filter(Objects::nonNull);
    }

    private static Stream<String> blessingGroups(TheaterRun run) {
        var buffs =
                run.getBlessings().stream()
                        .map(GameData.getRoleCombatBuffDataMap()::get)
                        .filter(Objects::nonNull)
                        .map(RoleCombatBuffData::getAbilityGroup);
        var level = run.getBlessingLevel() > 0 ? Stream.of(LEVEL_GROUP) : Stream.<String>empty();
        return Stream.of(buffs, builds(run).map(RoleCombatBuildData::getAbilityGroup), level)
                .flatMap(s -> s);
    }

    /** What the blessings' abilities read from the team. */
    static Map<String, Integer> blessingValues(TheaterRun run) {
        var values = new LinkedHashMap<String, Integer>();
        // Some blessings grow with the vigor the team has left.
        values.put(TEAM_VIGOR, run.teamVigor());
        values.put(BLESSING_LEVEL, run.getBlessingLevel());
        values.put(
                ENHANCEMENTS, (int) builds(run).filter(RoleCombatBuildData::isEnhancement).count());
        builds(run)
                .filter(b -> !b.isEnhancement())
                .flatMap(b -> Stream.of(b.getValues().split(",")))
                .map(v -> v.split(":"))
                .forEach(v -> values.put(v[0], Integer.parseInt(v[1])));
        return values;
    }

    private void nextAct(TheaterRun run) {
        if (run.isArcana()) {
            run.endArcana();
        } else {
            run.nextAct();
            this.drawAct(run);
        }
        this.player.save();
    }

    /** The player's own character, or the one that is lent for this run. */
    private Avatar avatar(int avatarId) {
        var run = this.run();
        var member = run == null ? null : run.member(avatarId);
        if (member == null || member.getTrialId() == 0 && member.getFriendId() == 0)
            return this.player.getAvatars().getAvatarById(avatarId);
        var known = this.lent.get(avatarId);
        if (known != null && known.getTrialAvatarId() == member.getTrialId()) return known;
        var avatar =
                member.getFriendId() == 0
                        ? this.lend(member.getTrialId())
                        : this.guests.guests(member.getFriendId(), List.of(avatarId)).stream()
                                .findFirst()
                                .orElse(null);
        if (avatar == null) return null;
        avatar.setAvatarType(Avatar.Type.MIRROR.getNumber());
        this.lent.put(avatarId, avatar);
        this.player.sendPacket(new PacketAvatarAddNotify(avatar, false));
        return avatar;
    }

    private Avatar lend(int trialId) {
        var data = GameData.getTrialAvatarDataMap().get(trialId);
        if (data == null) return null;
        int avatarId = data.getTrialAvatarParamList().get(0);
        var avatar = new Avatar(avatarId);
        avatar.setOwner(this.player);
        avatar.setTrialAvatarInfo(
                data.getTrialAvatarParamList().get(1),
                trialId,
                GrantReason.GRANT_REASON_BY_TRIAL_AVATAR_ACTIVITY,
                0);
        for (var item : avatar.getEquips().values()) {
            item.setEquipCharacter(avatarId);
            item.setOwner(this.player);
        }
        avatar.recalcStats();
        return avatar;
    }

    /** The opening characters of the season as they would be lent. */
    public List<Avatar> trialPreviews() {
        var season = season();
        if (season == null) return List.of();
        var schedule = GameData.getRoleCombatScheduleDataMap().get(season.scheduleId());
        var lineUp = GameData.getRoleCombatAvatarConfigDataMap().get(schedule.getAvatarConfigId());
        if (lineUp == null) return List.of();
        return lineUp.getTrialAvatarList().stream()
                .map(this::lend)
                .filter(Objects::nonNull)
                .toList();
    }

    /** How strong the own characters are, for the button that fills the main cast. */
    public Map<Integer, Float> avatarScores() {
        var scores = new LinkedHashMap<Integer, Float>();
        for (var avatar : this.player.getAvatars()) scores.put(avatar.getAvatarId(), score(avatar));
        return scores;
    }

    /** Levels of the character, its equipment and its talents; our own measure. */
    private static float score(Avatar avatar) {
        int equipment = 0;
        for (var item : avatar.getEquips().values())
            equipment += item.getLevel() * item.getItemData().getRankLevel();
        int talents = avatar.getSkillLevelMap().values().stream().mapToInt(l -> l).sum();
        return avatar.getLevel() * 10f
                + equipment
                + talents * 5f
                + avatar.getCoreProudSkillLevel() * 20f;
    }

    public Avatar lentAvatar(int avatarId) {
        return this.lent.get(avatarId);
    }

    public Avatar lentAvatarByGuid(long guid) {
        return this.lent.values().stream()
                .filter(a -> a.getGuid() == guid)
                .findFirst()
                .orElse(null);
    }

    /** Lent characters are only there as long as their run. */
    private void takeBackLent() {
        if (this.onStage || this.lent.isEmpty() || this.run() != null && !this.run().isFinished())
            return;
        this.player.sendPacket(
                new PacketAvatarDelNotify(
                        this.lent.values().stream().map(Avatar::getGuid).toList()));
        this.lent.clear();
    }

    private long guid(int avatarId) {
        var avatar = this.avatar(avatarId);
        return avatar == null ? 0 : avatar.getGuid();
    }

    /** Everybody starts an act with full life, also with the life the blessings add. */
    private void healFighters(List<Integer> avatarIds) {
        for (int id : avatarIds) {
            var avatar = this.avatar(id);
            avatar.setFightProperty(
                    FightProperty.FIGHT_PROP_CUR_HP,
                    avatar.getFightProperty(FightProperty.FIGHT_PROP_MAX_HP));
        }
    }

    private void healTeam() {
        var team = this.player.getTeamManager();
        team.reviveDeadAvatars(1f);
        team.getActiveTeam().forEach(e -> team.healAvatar(e.getAvatar(), 100, 0));
    }

    /** A won act ends with its result page; after a defeat the same act can be tried again. */
    private void endFight(boolean won) {
        this.fight = null;
        if (won || this.run() == null || !isStage(this.player.getSceneId())) return;
        this.healTeam();
        this.player.getScene().respawnPlayer(this.player, false);
        this.sendData();
        this.showKey(true);
    }

    private void showKey(boolean show) {
        var scene = this.player.getScene();
        int group = 200000000 + scene.getId() * 1000 + 1;
        var scripts = scene.getScriptManager();
        var stage = scripts.getGroupById(group);
        if (stage == null || stage.gadgets == null) return;
        for (var gadget : stage.gadgets.values()) {
            if (!isKey(gadget)) continue;
            var key = scene.getEntityByConfigId(gadget.config_id, group);
            if (!show && key != null)
                scene.removeEntity(key, VisionType.VisionType_VISION_REMOVE);
            if (!show || key != null) continue;
            var created = scripts.createGadget(group, stage.block_id, gadget);
            if (created != null) scene.addEntity(created);
        }
    }

    private void later(int seconds, Runnable task) {
        later(this.player, seconds, task);
    }

    /** The scheduler counts ticks, and how long one takes is a setting. */
    static void later(Player player, int seconds, Runnable task) {
        int ticks = Math.max(1, seconds * 1000 / Math.max(1, GAME_INFO.tickRateMs));
        player.getServer().getScheduler().scheduleDelayedTask(task, ticks);
    }

    private static RoleCombatFightRuleData rule(int poolId, int act) {
        return GameData.getRoleCombatFightRuleDataMap().values().stream()
                .filter(r -> r.getPoolId() == poolId && r.getRoomIndex() == act)
                .findFirst()
                .orElse(null);
    }

    private static int monsterLevel(TheaterRun run) {
        if (!run.isArcana())
            return rule(difficulty(run).getPoolId(), run.getAct()).getMonsterLevel();
        return run.getArcanas().stream()
                .filter(a -> a.getLevelId() == run.getArcanaLevel())
                .mapToInt(TheaterRun.Arcana::getMonsterLevel)
                .findFirst()
                .orElse(0);
    }

    /**
     * The Arcana challenges of a pool, each with another Lunar Arcana card. Which cards come depends
     * on the characters in the original, how is not known.
     */
    private static List<TheaterRun.Arcana> drawArcanas(RoleCombatDifficultyData difficulty) {
        var arcanas = new ArrayList<TheaterRun.Arcana>();
        int poolId = difficulty.getHardPoolId();
        if (poolId == 0) return arcanas;
        var random = ThreadLocalRandom.current();
        var cards = random.ints(1, ARCANA_CARDS + 1).distinct().iterator();
        GameData.getRoleCombatFightRuleDataMap().values().stream()
                .filter(r -> r.getPoolId() == poolId)
                .sorted(Comparator.comparingInt(RoleCombatFightRuleData::getRoomIndex))
                .forEach(
                        r -> {
                            int level =
                                    TheaterRun.drawLevel(
                                            r,
                                            GameData.getRoleCombatLevelDataMap().values(),
                                            random::nextInt);
                            if (level == 0) return;
                            arcanas.add(
                                    new TheaterRun.Arcana(
                                            level,
                                            // 12 and 24: what full parties use in the acts before.
                                            (r.getRoomIndex() - 1) * TheaterRun.FIGHTERS,
                                            r.getMonsterLevel(),
                                            cards.nextInt()));
                        });
        return arcanas;
    }

    private boolean drawAct(TheaterRun run) {
        var difficulty = difficulty(run);
        var rule = rule(difficulty.getPoolId(), run.getAct());
        int level =
                rule == null
                        ? 0
                        : TheaterRun.drawLevel(
                                rule,
                                GameData.getRoleCombatLevelDataMap().values(),
                                ThreadLocalRandom.current()::nextInt);
        if (level == 0) {
            Grasscutter.getLogger()
                    .warn(
                            "Theater: no fight for difficulty {} act {}",
                            run.getDifficultyId(),
                            run.getAct());
            return false;
        }
        run.setLevelId(level);
        return true;
    }

    /** The four characters for the next fight. */
    public boolean setFighters(List<Integer> avatarIds) {
        var run = this.run();
        if (run == null
                || !isStage(this.player.getSceneId())
                || !run.setFighters(avatarIds)) return false;
        var guids =
                avatarIds.stream()
                        .map(this::avatar)
                        .map(Avatar::getGuid)
                        .toList();
        this.onStage = true;
        avatarIds.forEach(
                id -> this.avatar(id).recalcStats(true));
        this.healFighters(avatarIds);
        var team = this.player.getTeamManager();
        team.setupTemporaryTeam(List.of(guids));
        team.useTemporaryTeam(0);
        this.setBlessings(true);
        this.player.save();
        return true;
    }

    public void sendData() {
        this.takeBackLent();
        this.player.sendPacket(new PacketRoleCombatDataNotify(this.data()));
    }

    /** The state of the run as the client shows it; empty without a run. */
    public RoleCombatData data() {
        var data = RoleCombatData.newBuilder();
        var run = this.run();
        if (run == null) return data.build();

        data.setCurRound(run.getAct())
                .setLevelId(run.playedLevelId())
                .setCoin(run.getCoin())
                .setWonRoundCount(run.getWonLevels().size())
                .setCurLevel(level(run))
                .setState(
                        run.isFinished()
                                ? RoleCombatState.RoleCombatState_ALL_FINISH
                                : run.isShowingEvents()
                                        ? RoleCombatState.RoleCombatState_READY_SELECT_CARD
                                        : run.isSettling()
                                        ? RoleCombatState.RoleCombatState_READY_SELECT_AVATAR
                                        : RoleCombatState.RoleCombatState_READY_ENTER_FIGHT);
        data.setEventInfo(this.eventInfo(run)).setBlessingLevel(run.getBlessingLevel());
        var events = this.events(run);
        for (int group : difficulty(run).getBuildGroups())
            if (events.buildStep(group) > 0)
                data.addBlessingStepList(
                        Uint32Pair.newBuilder().setKey(group).setValue(events.buildStep(group)));
        run.getCandidates().forEach(id -> data.addAvatarGuidList(this.guid(id)));
        run.getWonLevels()
                .forEach(id ->
                        data.addLevelList(
                                RoleCombatLevel.newBuilder().setLevelId(id).setIsFinish(true)));
        run.getArcanas()
                .forEach(a ->
                        data.addLevelList(
                                RoleCombatLevel.newBuilder()
                                        .setLevelId(a.getLevelId())
                                        .setTarotCardId(a.getCard())
                                        .setIsFinish(a.isWon())));
        for (var member : run.getMembers()) {
            var avatar = this.avatar(member.getAvatarId());
            if (avatar == null) continue;
            var type = type(member);
            data.addAvatarList(
                    RoleCombatAvatar.newBuilder()
                            .setAvatarId(member.getAvatarId())
                            .setAvatarLevel(avatar.getLevel())
                            .setCostumeId(avatar.getCostume())
                            .setAvatarElementType(
                                    avatar.getSkillDepot().getElementType().getValue())
                            .setAvatarType(type));
            if (!member.isJoined()) continue;
            data.addTeamAvatarList(
                    RoleCombatTeamAvatar.newBuilder()
                            .setAvatarGuid(avatar.getGuid())
                            .setUseTime(member.getUsed())
                            .setAvatarType(type));
        }
        return data.build();
    }
}
