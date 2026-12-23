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
package org.apache.syncope.core.logic;

import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.util.List;
import org.apache.syncope.common.lib.to.AnyTO;
import org.apache.syncope.common.lib.to.ChangesByCommitTO;
import org.apache.syncope.common.lib.to.EntityTO;
import org.apache.syncope.common.lib.to.ShadowTO;
import org.apache.syncope.common.lib.types.IdRepoEntitlement;
import org.apache.syncope.core.persistence.javers.dao.JaversAuditEventDAO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

public class JaversAuditLogic extends AbstractLogic<EntityTO> {

    private final JaversAuditEventDAO javersAuditEventDAO;

    public JaversAuditLogic(final JaversAuditEventDAO javersAuditEventDAO) {
        this.javersAuditEventDAO = javersAuditEventDAO;
    }

    @PreAuthorize(
            "hasRole('" + IdRepoEntitlement.AUDIT_SEARCH + "') and hasRole('" + IdRepoEntitlement.AUDIT_LIST + "')")
    public <T extends AnyTO> Page<ShadowTO<T>> shadows(
            final String key,
            final Pageable pageable,
            final Class<T> clazz) {
        return javersAuditEventDAO.searchForShadows(key, null, null, pageable, clazz);
    }

    @PreAuthorize(
            "hasRole('" + IdRepoEntitlement.AUDIT_SEARCH + "') and hasRole('" + IdRepoEntitlement.AUDIT_LIST + "')")
    public <T extends AnyTO> List<ChangesByCommitTO> changes(
            final String key,
            final String author,
            final OffsetDateTime from,
            final OffsetDateTime to,
            final Pageable pageable,
            final Class<T> clazz) {
        return javersAuditEventDAO.searchForChanges(key, author, from, to, pageable, clazz);
    }

    @Override
    protected EntityTO resolveReference(final Method method, final Object... args) throws UnresolvedReferenceException {
        throw new UnresolvedReferenceException();
    }
}
