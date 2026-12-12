package com.gamecafe.gamecafemanager.domain.repository;

import com.gamecafe.gamecafemanager.domain.model.BusinessDayRule;
import java.util.List;

public interface BusinessDayRuleRepository {
    List<BusinessDayRule> findAll();
}
