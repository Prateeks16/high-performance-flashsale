package com.prateek.flashsale.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

@Configuration
public class DebeziumConfiguration {

    @Value("${debezium.datasource.hostname:localhost}")
    private String hostname;

    @Value("${debezium.datasource.port:5432}")
    private String port;

    @Value("${debezium.datasource.user:postgres}")
    private String user;

    @Value("${debezium.datasource.password:root}")
    private String password;

    @Value("${debezium.datasource.dbname:flashsale}")
    private String dbname;

    @Bean
    public Properties debeziumProperties() {
        Properties props = new Properties();
        props.setProperty("name", "flashsale-cdc-engine");
        props.setProperty("connector.class", "io.debezium.connector.postgresql.PostgresConnector");
        props.setProperty("database.hostname", hostname);
        props.setProperty("database.port", port);
        props.setProperty("database.user", user);
        props.setProperty("database.password", password);
        props.setProperty("database.dbname", dbname);
        props.setProperty("database.server.name", "flashsale-cdc");
        props.setProperty("topic.prefix", "flashsale-cdc");
        props.setProperty("table.include.list", "public.outbox");
        props.setProperty("plugin.name", "pgoutput");
        props.setProperty("offset.storage", "org.apache.kafka.connect.storage.FileOffsetBackingStore");
        props.setProperty("offset.storage.file.filename", "./debezium-offsets.dat");
        props.setProperty("offset.flush.interval.ms", "5000");
        props.setProperty("schema.history.internal", "io.debezium.storage.file.history.FileSchemaHistory");
        props.setProperty("schema.history.internal.file.filename", "./debezium-schema-history.dat");
        props.setProperty("snapshot.mode", "initial");
        return props;
    }
}
