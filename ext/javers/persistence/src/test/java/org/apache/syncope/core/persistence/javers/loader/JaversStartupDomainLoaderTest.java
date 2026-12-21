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
package org.apache.syncope.core.persistence.javers.loader;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.apache.syncope.common.keymaster.client.api.DomainOps;
import org.apache.syncope.common.keymaster.client.api.model.JPADomain;
import org.apache.syncope.core.persistence.javers.JaversDomainProperties;
import org.apache.syncope.core.persistence.javers.JaversPersistenceProperties;
import org.apache.syncope.core.persistence.jpa.spring.CommonEntityManagerFactoryConf;
import org.javers.core.Javers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.transaction.support.CallbackPreferringPlatformTransactionManager;

public class JaversStartupDomainLoaderTest {

    private static final String TEST_DOMAIN = "testDomain";

    private static final String TEST_BEAN = "javersTestDomain";

    private static final String OTHER_DOMAIN = "OtherDomain";

    private static final String OTHER_BEAN = "javersOtherDomain";

    private GenericApplicationContext ctx;

    private JaversStartupDomainLoader loader;

    @BeforeEach
    void setUp() {
        ctx = new GenericApplicationContext();
        ctx.refresh();

        DomainOps domainOps = mock(DomainOps.class);
        when(domainOps.list()).thenReturn(List.of(
                new JPADomain.Builder(TEST_DOMAIN).build(), new JPADomain.Builder(OTHER_DOMAIN).build()));

        JaversPersistenceProperties properties = new JaversPersistenceProperties();
        for (String domain : List.of(TEST_DOMAIN, OTHER_DOMAIN)) {
            JaversDomainProperties domainProperties = new JaversDomainProperties();
            domainProperties.setKey(domain);
            properties.getDomain().add(domainProperties);
        }

        // The mocked transaction manager leaves schema initialization unexecuted.
        loader = new JaversStartupDomainLoader(ctx, domainOps, new CommonEntityManagerFactoryConf(),
                mock(CallbackPreferringPlatformTransactionManager.class), () -> {
                    throw new AssertionError("Unexpected JDBC connection");
                }, properties);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    void unloadsOnlyRequestedDomain() {
        loader.load();
        ctx.getBean(TEST_BEAN, Javers.class);
        Javers other = ctx.getBean(OTHER_BEAN, Javers.class);
        DefaultListableBeanFactory beanFactory = ctx.getDefaultListableBeanFactory();
        assertTrue(beanFactory.containsSingleton(TEST_BEAN));

        loader.unload(TEST_DOMAIN);

        assertFalse(beanFactory.containsBeanDefinition(TEST_BEAN));
        assertFalse(beanFactory.containsSingleton(TEST_BEAN));
        assertTrue(beanFactory.containsBeanDefinition(OTHER_BEAN));
        assertSame(other, ctx.getBean(OTHER_BEAN, Javers.class));
        assertDoesNotThrow(() -> loader.unload(TEST_DOMAIN));
    }

    @Test
    void unloadsUninstantiatedBean() {
        loader.load(TEST_DOMAIN);
        DefaultListableBeanFactory beanFactory = ctx.getDefaultListableBeanFactory();
        assertTrue(beanFactory.containsBeanDefinition(TEST_BEAN));
        assertFalse(beanFactory.containsSingleton(TEST_BEAN));

        loader.unload(TEST_DOMAIN);

        assertFalse(beanFactory.containsBeanDefinition(TEST_BEAN));
    }

    @Test
    void ignoresUnregisteredDomain() {
        assertDoesNotThrow(() -> loader.unload("UnknownDomain"));
    }

    @Test
    void registersNewBeanAfterUnload() {
        loader.load(TEST_DOMAIN);
        Javers first = ctx.getBean(TEST_BEAN, Javers.class);

        loader.unload(TEST_DOMAIN);
        loader.load(TEST_DOMAIN);

        assertNotSame(first, ctx.getBean(TEST_BEAN, Javers.class));
    }
}
