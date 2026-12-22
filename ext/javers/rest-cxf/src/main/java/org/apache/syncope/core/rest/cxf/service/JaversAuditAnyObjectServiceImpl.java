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
package org.apache.syncope.core.rest.cxf.service;

import java.time.OffsetDateTime;
import java.util.List;
import org.apache.syncope.common.lib.to.AnyObjectTO;
import org.apache.syncope.common.lib.to.ChangesByCommitTO;
import org.apache.syncope.common.lib.to.PagedResult;
import org.apache.syncope.common.lib.to.ShadowTO;
import org.apache.syncope.common.rest.api.beans.AnyQuery;
import org.apache.syncope.common.rest.api.service.JaversAuditAnyObjectService;
import org.apache.syncope.core.logic.JaversAuditLogic;

public class JaversAuditAnyObjectServiceImpl extends AbstractService implements JaversAuditAnyObjectService {

    private final JaversAuditLogic javersAuditLogic;

    public JaversAuditAnyObjectServiceImpl(final JaversAuditLogic javersAuditLogic) {
        this.javersAuditLogic = javersAuditLogic;
    }

    @Override
    public PagedResult<ShadowTO<AnyObjectTO>> shadows(final String key, final int page, final int size) {
        return buildPagedResult(
                javersAuditLogic.shadows(key, pageable(new AnyQuery.Builder().page(page).size(size).build()),
                        AnyObjectTO.class));
    }

    @Override
    public List<ChangesByCommitTO> changes(
            final String key,
            final String author,
            final OffsetDateTime from,
            final OffsetDateTime to,
            final int page,
            final int size) {
        return javersAuditLogic.changes(key, author, from, to,
                pageable(new AnyQuery.Builder().page(page).size(size).build()), AnyObjectTO.class);
    }
}
