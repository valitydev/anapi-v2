package dev.vality.anapi.v2.security;

import jakarta.annotation.Nullable;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Set;

@Builder
@Data
public class AccessData {

    private final String operationId;
    private final String partyId;
    @Nullable
    private final List<String> shopIds;
    @Nullable
    private final String fileId;
    @Nullable
    private final String reportId;
    private final String realm;
    @Nullable
    private final String reportPartyId;
    @Nullable
    private final String reportShopId;
    @Nullable
    private final Set<String> reportFileIds;

}
