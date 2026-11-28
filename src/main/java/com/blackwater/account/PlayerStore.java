package com.blackwater.account;

import com.blackwater.campaign.Progress;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Players, their best results and their finished runs. */
@Repository
public class PlayerStore {
    public record Login(Player player, String passwordHash) {}

    private final JdbcClient db;
    private final Clock clock;

    PlayerStore(JdbcClient db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    private Timestamp now() {
        return Timestamp.from(clock.instant());
    }

    /** Creates a player; empty if the nickname is taken. */
    public Optional<Player> create(String nickname, String googleSub, String passwordHash) {
        try {
            db.sql("insert into players (nickname, nickname_key, google_sub, password_hash, created_at) values (?, ?, ?, ?, ?)")
                    .params(nickname, Nicknames.key(nickname), googleSub, passwordHash, now()).update();
            return Optional.of(byNickname(nickname).orElseThrow().player());
        } catch (DuplicateKeyException e) {
            return Optional.empty();
        }
    }

    public Optional<Login> byNickname(String nickname) {
        return db.sql("select id, nickname, password_hash from players where nickname_key = ?").param(Nicknames.key(nickname))
                .query((rs, i) -> new Login(new Player(rs.getLong("id"), rs.getString("nickname")), rs.getString("password_hash")))
                .optional();
    }

    public Optional<Player> byGoogle(String sub) {
        return db.sql("select id, nickname from players where google_sub = ?").param(sub)
                .query((rs, i) -> new Player(rs.getLong("id"), rs.getString("nickname"))).optional();
    }

    public Optional<Player> byId(long id) {
        return db.sql("select id, nickname from players where id = ?").param(id)
                .query((rs, i) -> new Player(rs.getLong("id"), rs.getString("nickname"))).optional();
    }

    public Progress progress(long playerId) {
        Progress progress = new Progress();
        db.sql("select level_id, stars, best_millis, best_power from level_bests where player_id = ?").param(playerId)
                .query((rs, i) -> progress.record(rs.getString("level_id"),
                        new Progress.Best(rs.getInt("stars"), rs.getLong("best_millis"), rs.getInt("best_power"))))
                .list();
        return progress;
    }

    /** Stores a finished campaign run and keeps the best of each measure for its level. */
    @Transactional
    public void recordRun(long playerId, String levelId, boolean escaped, int stars, long millis, int power, boolean assisted) {
        db.sql("insert into runs (player_id, level_id, escaped, stars, millis, power, assisted, finished_at) values (?, ?, ?, ?, ?, ?, ?, ?)")
                .params(playerId, levelId, escaped, stars, millis, power, assisted, now()).update();
        if (escaped) saveBest(playerId, levelId, new Progress.Best(stars, millis, power));
    }

    /** Merges a result into the stored best for that level. */
    @Transactional
    public void saveBest(long playerId, String levelId, Progress.Best result) {
        Progress current = progress(playerId);
        if (!current.record(levelId, result)) return;
        Progress.Best best = current.all().get(levelId);
        int changed = db.sql("update level_bests set stars = ?, best_millis = ?, best_power = ?, updated_at = ? where player_id = ? and level_id = ?")
                .params(best.stars(), best.millis(), best.power(), now(), playerId, levelId).update();
        if (changed == 0) {
            db.sql("insert into level_bests (player_id, level_id, stars, best_millis, best_power, updated_at) values (?, ?, ?, ?, ?, ?)")
                    .params(playerId, levelId, best.stars(), best.millis(), best.power(), now()).update();
        }
    }

    public void delete(long playerId) {
        db.sql("delete from players where id = ?").param(playerId).update();
    }
}
