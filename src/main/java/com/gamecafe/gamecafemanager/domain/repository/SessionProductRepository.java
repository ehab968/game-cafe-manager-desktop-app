package com.gamecafe.gamecafemanager.domain.repository;

import com.gamecafe.gamecafemanager.domain.model.SessionProduct;
import com.gamecafe.gamecafemanager.domain.model.ProductPriceOption;
import java.util.List;

/**
 * Persistence protocol for session product purchases.
 */
public interface SessionProductRepository {

    /**
     * Atomically reserves stock, stores the purchase snapshots, and updates
     * session product/final totals.
     */
    SessionProduct addToActiveSession(long sessionId, long productId, int quantity);

    SessionProduct addToActiveSession(long sessionId, long productId, int quantity,
            ProductPriceOption option);

    List<SessionProduct> findBySessionId(long sessionId);
}
