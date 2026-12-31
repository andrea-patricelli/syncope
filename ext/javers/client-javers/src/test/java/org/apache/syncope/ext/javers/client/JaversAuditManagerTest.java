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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.apache.syncope.common.lib.SyncopeConstants;
import org.apache.syncope.core.persistence.api.entity.RelationshipType;
import org.apache.syncope.core.provisioning.api.data.AnyObjectDataBinder;
import org.apache.syncope.core.provisioning.api.data.GroupDataBinder;
import org.apache.syncope.core.provisioning.api.data.UserDataBinder;
import org.apache.syncope.core.provisioning.api.event.EntityLifecycleEvent;
import org.apache.syncope.ext.javers.client.util.JaversDomainLocator;
import org.identityconnectors.framework.common.objects.SyncDeltaType;
import org.javers.core.Javers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class JaversAuditManagerTest {

    @ParameterizedTest
    @EnumSource(value = SyncDeltaType.class, names = { "CREATE", "UPDATE", "DELETE" })
    void ignoresRelationshipTypeEvents(final SyncDeltaType type) {
        JaversDomainLocator locator = mock(JaversDomainLocator.class);
        UserDataBinder userDataBinder = mock(UserDataBinder.class);
        GroupDataBinder groupDataBinder = mock(GroupDataBinder.class);
        AnyObjectDataBinder anyObjectDataBinder = mock(AnyObjectDataBinder.class);
        Javers javers = mock(Javers.class);
        when(locator.getBean(SyncopeConstants.MASTER_DOMAIN, Javers.class)).thenReturn(javers);

        JaversAuditManager manager = new JaversAuditManager(locator, userDataBinder, groupDataBinder,
                anyObjectDataBinder);
        EntityLifecycleEvent<RelationshipType> event = new EntityLifecycleEvent<>(
                this, type, mock(RelationshipType.class), SyncopeConstants.MASTER_DOMAIN);

        assertDoesNotThrow(() -> manager.entity(event));
        verifyNoInteractions(locator, userDataBinder, groupDataBinder, anyObjectDataBinder, javers);
    }
}
