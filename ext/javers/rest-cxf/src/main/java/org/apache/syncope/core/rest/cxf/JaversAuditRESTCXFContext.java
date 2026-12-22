/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.syncope.core.rest.cxf;

import org.apache.syncope.common.lib.to.AnyObjectTO;
import org.apache.syncope.common.lib.to.GroupTO;
import org.apache.syncope.common.lib.to.UserTO;
import org.apache.syncope.common.rest.api.service.JaversAuditService;
import org.apache.syncope.core.logic.JaversAuditLogic;
import org.apache.syncope.core.rest.cxf.service.JaversAuditAnyObjectServiceImpl;
import org.apache.syncope.core.rest.cxf.service.JaversAuditGroupServiceImpl;
import org.apache.syncope.core.rest.cxf.service.JaversAuditUserServiceImpl;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class JaversAuditRESTCXFContext {

    @ConditionalOnMissingBean
    @Bean
    public JaversAuditService<UserTO> javersAuditUserService(final JaversAuditLogic javersAuditLogic) {
        return new JaversAuditUserServiceImpl(javersAuditLogic);
    }

    @ConditionalOnMissingBean
    @Bean
    public JaversAuditService<GroupTO> javersAuditGroupService(final JaversAuditLogic javersAuditLogic) {
        return new JaversAuditGroupServiceImpl(javersAuditLogic);
    }

    @ConditionalOnMissingBean
    @Bean
    public JaversAuditService<AnyObjectTO> javersAuditAnyObjectService(final JaversAuditLogic javersAuditLogic) {
        return new JaversAuditAnyObjectServiceImpl(javersAuditLogic);
    }

}
