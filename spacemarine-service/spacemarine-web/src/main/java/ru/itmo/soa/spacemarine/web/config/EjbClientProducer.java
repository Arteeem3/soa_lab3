package ru.itmo.soa.spacemarine.web.config;

import ru.itmo.soa.spacemarine.api.ejb.SpaceMarineRemote;

import javax.enterprise.context.ApplicationScoped;
import javax.enterprise.context.Dependent;
import javax.enterprise.inject.Produces;
import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.util.Properties;
import java.util.logging.Logger;

@ApplicationScoped
public class EjbClientProducer {

    private static final Logger LOG = Logger.getLogger(EjbClientProducer.class.getName());
    private static final String DEFAULT_JNDI =
            "java:global/spacemarine-ejb/SpaceMarineEjbBean!ru.itmo.soa.spacemarine.api.ejb.SpaceMarineRemote";

    @Produces
    @Dependent
    public SpaceMarineRemote produceSpaceMarineRemote() {
        String jndiName = resolveConfig("ejb.jndi-name", "EJB_JNDI_NAME", DEFAULT_JNDI);
        String providerUrl = resolveConfig("ejb.provider-url", "EJB_PROVIDER_URL", "");

        Context context = null;
        try {
            if (!providerUrl.isEmpty()) {
                Properties props = new Properties();
                props.put(Context.INITIAL_CONTEXT_FACTORY, "org.wildfly.naming.client.WildFlyInitialContextFactory");
                props.put(Context.PROVIDER_URL, providerUrl);
                LOG.info("Looking up Remote EJB '" + jndiName + "' via remote provider: " + providerUrl);
                context = new InitialContext(props);
            } else {
                LOG.info("Looking up Remote EJB in JNDI: " + jndiName);
                context = new InitialContext();
            }
            Object ref = context.lookup(jndiName);
            LOG.info("Bound SpaceMarineRemote EJB proxy: " + ref.getClass().getName());
            return (SpaceMarineRemote) ref;
        } catch (NamingException ex) {
            throw new IllegalStateException("Failed to lookup SpaceMarineRemote EJB at " + jndiName, ex);
        } finally {
            if (context != null) {
                try {
                    context.close();
                } catch (NamingException ignored) {
                }
            }
        }
    }

    private static String resolveConfig(String sysProp, String envVar, String defaultValue) {
        String val = System.getProperty(sysProp);
        if (val != null && !val.trim().isEmpty()) {
            return val.trim();
        }
        val = System.getenv(envVar);
        if (val != null && !val.trim().isEmpty()) {
            return val.trim();
        }
        return defaultValue;
    }
}
