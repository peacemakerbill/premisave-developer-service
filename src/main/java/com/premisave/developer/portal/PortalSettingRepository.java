package com.premisave.developer.portal;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface PortalSettingRepository extends MongoRepository<PortalSetting, String> {
}
