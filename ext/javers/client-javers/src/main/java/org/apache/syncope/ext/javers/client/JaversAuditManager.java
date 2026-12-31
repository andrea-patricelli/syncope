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
package org.apache.syncope.ext.javers.client;

import org.apache.syncope.common.lib.to.AnyObjectTO;
import org.apache.syncope.common.lib.to.GroupTO;
import org.apache.syncope.common.lib.to.UserTO;
import org.apache.syncope.core.persistence.api.entity.Any;
import org.apache.syncope.core.persistence.api.entity.Entity;
import org.apache.syncope.core.persistence.api.entity.anyobject.AnyObject;
import org.apache.syncope.core.persistence.api.entity.group.Group;
import org.apache.syncope.core.persistence.api.entity.user.User;
import org.apache.syncope.core.provisioning.api.data.AnyObjectDataBinder;
import org.apache.syncope.core.provisioning.api.data.GroupDataBinder;
import org.apache.syncope.core.provisioning.api.data.UserDataBinder;
import org.apache.syncope.core.provisioning.api.event.EntityLifecycleEvent;
import org.apache.syncope.core.spring.security.AuthContextUtils;
import org.apache.syncope.ext.javers.client.util.JaversDomainLocator;
import org.identityconnectors.framework.common.objects.SyncDeltaType;
import org.javers.core.Javers;
import org.javers.repository.jql.InstanceIdDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

public class JaversAuditManager {

    private static final Logger LOG = LoggerFactory.getLogger(JaversAuditManager.class);

    protected final JaversDomainLocator javersDomainLocator;

    private final UserDataBinder userDataBinder;

    private final GroupDataBinder groupDataBinder;

    private final AnyObjectDataBinder anyObjectDataBinder;

    public JaversAuditManager(
            final JaversDomainLocator javersDomainLocator,
            final UserDataBinder userDataBinder,
            final GroupDataBinder groupDataBinder,
            final AnyObjectDataBinder anyObjectDataBinder) {
        this.javersDomainLocator = javersDomainLocator;
        this.userDataBinder = userDataBinder;
        this.groupDataBinder = groupDataBinder;
        this.anyObjectDataBinder = anyObjectDataBinder;
    }

    @TransactionalEventListener
    @Transactional(
            transactionManager = "domainTransactionManager",
            propagation = Propagation.REQUIRES_NEW
    )
    public void entity(final EntityLifecycleEvent<? extends Entity> event) {
        if (!(event.getEntity() instanceof Any)) {
            return;
        }

        Javers javers = javersDomainLocator.getBean(AuthContextUtils.getDomain(), Javers.class);

        LOG.info("About to audit {} for {}", event.getType().name(), event.getEntity());

        if (event.getEntity() instanceof User) {
            if (event.getType() == SyncDeltaType.CREATE_OR_UPDATE || event.getType() == SyncDeltaType.CREATE
                    || event.getType() == SyncDeltaType.UPDATE) {
                UserTO userTO = userDataBinder.getUserTO((User) event.getEntity(), true);
                LOG.debug("About to commit CREATE_OR_UPDATE event on user {} with additional infos {}",
                        userTO.getUsername(), event.getAdditionalInfos());
                javers.commit(AuthContextUtils.getUsername(), userTO, event.getAdditionalInfos());
            } else if (event.getType() == SyncDeltaType.DELETE) {
                LOG.debug("About to commit DELETE event on user {} with additional infos {}",
                        ((User) event.getEntity()).getUsername(), event.getAdditionalInfos());
                javers.commitShallowDeleteById(AuthContextUtils.getUsername(),
                        InstanceIdDTO.instanceId(event.getEntity().getKey(), UserTO.class), event.getAdditionalInfos());
            }
        } else if (event.getEntity() instanceof Group) {
            if (event.getType() == SyncDeltaType.CREATE_OR_UPDATE || event.getType() == SyncDeltaType.CREATE
                    || event.getType() == SyncDeltaType.UPDATE) {
                GroupTO groupTO = groupDataBinder.getGroupTO((Group) event.getEntity(), true);
                LOG.debug("About to commit CREATE_OR_UPDATE event on group {} with additional infos {}",
                        groupTO.getName(), event.getAdditionalInfos());
                javers.commit(AuthContextUtils.getUsername(), groupTO, event.getAdditionalInfos());
            } else if (event.getType() == SyncDeltaType.DELETE) {
                LOG.debug("About to commit DELETE event on group {} with additional infos {}",
                        ((Group) event.getEntity()).getName(), event.getAdditionalInfos());
                javers.commitShallowDeleteById(AuthContextUtils.getUsername(),
                        InstanceIdDTO.instanceId(event.getEntity().getKey(), GroupTO.class),
                        event.getAdditionalInfos());
            }
        } else {
            if (event.getType() == SyncDeltaType.CREATE_OR_UPDATE || event.getType() == SyncDeltaType.CREATE
                    || event.getType() == SyncDeltaType.UPDATE) {
                AnyObjectTO anyObjectTO = anyObjectDataBinder.getAnyObjectTO((AnyObject) event.getEntity(), true);
                LOG.debug("About to commit CREATE_OR_UPDATE event on any object {} with additional infos {}",
                        anyObjectTO.getName(), event.getAdditionalInfos());
                javers.commit(AuthContextUtils.getUsername(), anyObjectTO, event.getAdditionalInfos());
            } else if (event.getType() == SyncDeltaType.DELETE) {
                LOG.debug("About to commit DELETE event on any object {} with additional infos {}",
                        ((AnyObject) event.getEntity()).getName(), event.getAdditionalInfos());
                javers.commitShallowDeleteById(AuthContextUtils.getUsername(),
                        InstanceIdDTO.instanceId(event.getEntity().getKey(), AnyObjectTO.class),
                        event.getAdditionalInfos());
            }
        }
    }
}
