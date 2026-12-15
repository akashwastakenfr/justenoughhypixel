package fun.ascent.common.user;

import fun.ascent.database.Database;
import fun.ascent.database.PlayerProfile;
import fun.ascent.database.PlayerRepository;
import org.bson.Document;

import java.util.UUID;

/**
 * Bridge between the user cache and the SQLite-backed player repository.
 */
public class UserDatabase {

    public static void connect(String path) {
        Database.connect(path);
    }

    public static User loadUser(UUID uuid) {
        PlayerProfile profile = PlayerProfile.load(uuid);
        if (profile == null) return null;

        User user = new User();
        user.setUuid(uuid);
        user.setName(profile.getName());
        user.setLevel(profile.getLevel());

        try {
            user.setRank(Rank.valueOf(profile.getRank()));
        } catch (IllegalArgumentException e) {
            user.setRank(Rank.DEFAULT);
        }

        Document achievements = PlayerRepository.getSection(uuid, "achievements");
        if (achievements != null) {
            Object pointsObj = achievements.get("points");
            if (pointsObj instanceof Number n) {
                user.setAchievementPoints(n.intValue());
            } else {
                user.setAchievementPoints(0);
            }
        }

        return user;
    }

    public static void saveUser(User user) {
        PlayerProfile profile = PlayerProfile.load(user.getUuid());
        if (profile == null) {
            profile = new PlayerProfile(
                    user.getUuid(),
                    user.getName(),
                    user.getRank().name(),
                    1,
                    System.currentTimeMillis(),
                    System.currentTimeMillis()
            );
        } else {
            profile.setName(user.getName());
            profile.setRank(user.getRank().name());
            profile.setLastSeen(System.currentTimeMillis());
        }
        profile.save();
    }
}
