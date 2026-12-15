package fun.ascent.service.friend;

import fun.ascent.common.service.AbstractSkyBlockService;
import fun.ascent.common.service.ServiceType;
import fun.ascent.common.service.SkyBlockService;
import fun.ascent.common.service.redis.ServiceToServerManager;

public class FriendService extends AbstractSkyBlockService {
    public FriendService() {
        super(ServiceType.FRIEND, "fun.ascent.service.friend.endpoints");
    }

    public static void main(String[] args) {
        new FriendDatabase(null).connect(null);

        FriendCache.startExpirationChecker();

        ServiceToServerManager.initialize(ServiceType.FRIEND);

        SkyBlockService.init(new FriendService());
    }
}
