package com.asm.entity.graph;

import lombok.Data;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.util.HashSet;
import java.util.Set;

@Node("Service")
@Data
public class ServiceNode {
    @Id
    private String id; // IP:Port
    private int port;
    private String banner;

    @Relationship(type = "VULNERABLE_TO", direction = Relationship.Direction.OUTGOING)
    private Set<VulnerabilityNode> vulnerabilities = new HashSet<>();
}
