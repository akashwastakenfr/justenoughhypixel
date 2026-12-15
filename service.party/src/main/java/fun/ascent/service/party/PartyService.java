package fun.ascent.service.party;

import fun.ascent.common.service.AbstractSkyBlockService;
import fun.ascent.common.service.ServiceType;
import fun.ascent.common.service.SkyBlockService;
import fun.ascent.common.service.redis.ServiceToServerManager;

public class PartyService extends AbstractSkyBlockService {
    public PartyService() {
        super(ServiceType.PARTY, "fun.ascent.service.party.endpoints");
    }

    public static void main(String[] args) {
        new PartyDatabase(null).connect(null);

        PartyCache.startExpirationChecker();

        ServiceToServerManager.initialize(ServiceType.PARTY);

        SkyBlockService.init(new PartyService());
    }
}
