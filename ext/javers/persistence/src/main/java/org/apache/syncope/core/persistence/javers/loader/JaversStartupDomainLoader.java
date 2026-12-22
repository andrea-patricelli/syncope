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

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.apache.syncope.common.keymaster.client.api.DomainOps;
import org.apache.syncope.common.keymaster.client.api.model.Domain;
import org.apache.syncope.common.keymaster.client.api.model.JPADomain;
import org.apache.syncope.common.lib.to.AnyObjectTO;
import org.apache.syncope.common.lib.to.GroupTO;
import org.apache.syncope.common.lib.to.UserTO;
import org.apache.syncope.core.persistence.api.DomainHolder;
import org.apache.syncope.core.persistence.api.SyncopeCoreLoader;
import org.apache.syncope.core.persistence.javers.JaversDomainProperties;
import org.apache.syncope.core.persistence.javers.JaversPersistenceProperties;
import org.apache.syncope.core.persistence.javers.OpenJpaUnproxyObjectAccessHook;
import org.javers.core.Javers;
import org.javers.core.metamodel.clazz.EntityDefinitionBuilder;
import org.javers.repository.sql.ConnectionProvider;
import org.javers.repository.sql.DialectName;
import org.javers.repository.sql.SqlRepositoryBuilder;
import org.javers.spring.jpa.TransactionalJpaJaversBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.transaction.PlatformTransactionManager;

public class JaversStartupDomainLoader implements SyncopeCoreLoader {

    protected static final Logger LOG = LoggerFactory.getLogger(JaversStartupDomainLoader.class);

    protected final ConfigurableApplicationContext ctx;

    protected final DomainOps domainOps;

    protected final DomainHolder<DataSource> domainHolder;

    protected final JaversPersistenceProperties persistenceProperties;

    protected final PlatformTransactionManager domainTransactionManager;

    protected final ConnectionProvider connectionProvider;

    public JaversStartupDomainLoader(
            final ConfigurableApplicationContext ctx,
            final DomainOps domainOps,
            final DomainHolder<DataSource> domainHolder,
            final PlatformTransactionManager domainTransactionManager,
            final ConnectionProvider connectionProvider,
            final JaversPersistenceProperties persistenceProperties) {

        this.ctx = ctx;
        this.domainOps = domainOps;
        this.domainHolder = domainHolder;
        this.persistenceProperties = persistenceProperties;
        this.domainTransactionManager = domainTransactionManager;
        this.connectionProvider = connectionProvider;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void load() {
        Map<String, JPADomain> keymasterDomains =
                domainOps.list().stream().collect(Collectors.toMap(Domain::getKey, JPADomain.class::cast));

        persistenceProperties.getDomain()
                .stream()
                .filter(d -> !domainHolder.getDomains().containsKey(d.getKey()))
                .forEach(domainProps -> {
                    if (keymasterDomains.containsKey(domainProps.getKey())) {
                        LOG.info("Javers initialization for domain {}", domainProps.getKey());
                        buildAndRegisterJavers(domainProps.getKey(), domainProps.getDatabaseDialect());
                    } else {
                        LOG.warn("Domain {} not found in KeyMaster, skipping Javers initialization",
                                domainProps.getKey());
                    }
                });
    }

    @Override
    public void load(final String domain) {
        if (ctx.containsBean(javersBeanName(domain))) {
            LOG.info("Javers for domain {} already initialized, skipping loading", domain);
            return;
        }

        Optional<JaversDomainProperties> configuredDomain = persistenceProperties.getDomain().stream()
                .filter(dp -> domain.equalsIgnoreCase(dp.getKey()))
                .findFirst();
        if (configuredDomain.isPresent()) {
            buildAndRegisterJavers(domain, configuredDomain.get().getDatabaseDialect());
            return;
        }

        Domain keymasterDomain = domainOps.list().stream()
                .filter(candidate -> domain.equals(candidate.getKey()))
                .findFirst()
                .orElse(null);
        if (keymasterDomain instanceof JPADomain jpaDomain
                && Strings.CS.startsWith(jpaDomain.getJdbcURL(), "jdbc:postgresql:")) {
            buildAndRegisterJavers(domain, DialectName.POSTGRES.name());
        } else {
            LOG.warn("Skipping Javers initialization for domain {}: no explicit dialect and no PostgreSQL "
                    + "domain in Keymaster", domain);
        }
    }

    @Override
    public void unload(final String domain) {
        String beanName = javersBeanName(domain);
        DefaultListableBeanFactory beanFactory = beanFactory();
        if (beanFactory.containsBeanDefinition(beanName)) {
            // Removing the definition also destroys its singleton, if instantiated.
            beanFactory.removeBeanDefinition(beanName);
            LOG.info("Javers for domain {} unloaded. Bean definition for [{}] removed", domain, beanName);
        }
    }

    protected void buildAndRegisterJavers(final String domain, final String dialect) {
        String beanName = javersBeanName(domain);
        LOG.info("Javers initialization for domain {}, registering singleton bean {}", domain, beanName);

        beanFactory().registerBeanDefinition(beanName, BeanDefinitionBuilder.rootBeanDefinition(Javers.class,
                () -> TransactionalJpaJaversBuilder.javers()
                        .withTxManager(domainTransactionManager)
                        .withObjectAccessHook(new OpenJpaUnproxyObjectAccessHook())
                        .registerJaversRepository(SqlRepositoryBuilder.sqlRepository()
                                .withConnectionProvider(connectionProvider)
                                .withDialect(DialectName.valueOf(dialect))
                                .build())
                        .registerEntity(EntityDefinitionBuilder.entityDefinition(UserTO.class)
                                .withIdPropertyName("key")
                                .withIgnoredProperties(
                                        List.of("password", "lastChangeDate", "lastChangeContext", "lastModifier",
                                                "creationDate", "creator"))
                                .build())
                        .registerEntity(EntityDefinitionBuilder.entityDefinition(GroupTO.class)
                                .withIdPropertyName("key")
                                .withIgnoredProperties(
                                        List.of("userMembershipCount", "anyObjectMembershipCount", "lastChangeDate",
                                                "lastChangeContext", "lastModifier", "creationDate", "creator"))
                                .build())
                        .registerEntity(EntityDefinitionBuilder.entityDefinition(AnyObjectTO.class)
                                .withIdPropertyName("key")
                                .withIgnoredProperties(
                                        List.of("lastChangeDate", "lastChangeContext", "lastModifier", "creationDate",
                                                "creator"))
                                .build())
                        .registerIgnoredClassesStrategy(c -> c.getName().startsWith("org.apache.syncope"))
                        .build()).getBeanDefinition());
        LOG.info("Javers for domain {} successfully initiated. Bean definition for [{}] created", domain,
                beanName);
    }

    protected DefaultListableBeanFactory beanFactory() {
        return (DefaultListableBeanFactory) ctx.getBeanFactory();
    }

    private static String javersBeanName(final String domain) {
        return "javers" + StringUtils.capitalize(domain);
    }

}
