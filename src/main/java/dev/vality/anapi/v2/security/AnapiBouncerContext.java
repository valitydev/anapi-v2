package dev.vality.anapi.v2.security;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Set;

@Builder
@Data
public class AnapiBouncerContext {

    private final String tokenId;
    private final String userId;
    private final String operationId;
    private final String partyId;
    private final List<String> shopIds;
    private final String reportId;
    private final String fileId;
    private final String reportPartyId;
    private final String reportShopId;
    private final Set<String> reportFileIds;


}
