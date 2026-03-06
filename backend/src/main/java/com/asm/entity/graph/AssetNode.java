package com.asm.entity.graph;

import lombok.Data;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.util.HashSet;
import java.util.Set;

@Node("Asset")
@Data
public class AssetNode {
    @Id
    private String id; // hostname or IP
    private String type; // DOMAIN, SUBDOMAIN, IP
    private String classification; // PRODUCTION, EXTERNAL, etc.

    @Relationship(type = "EXPOSES", direction = Relationship.Direction.OUTGOING)
    private Set<ServiceNode> exposedServices = new HashSet<>();

    @Relationship(type = "HOSTS", direction = Relationship.Direction.OUTGOING)
    private Set<AssetNode> subdomains = new HashSet<>();
}
