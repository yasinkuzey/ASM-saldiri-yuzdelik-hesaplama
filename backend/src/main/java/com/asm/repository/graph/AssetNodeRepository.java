package com.asm.repository.graph;

import com.asm.entity.graph.AssetNode;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface AssetNodeRepository extends Neo4jRepository<AssetNode, String> {

    @Query("MATCH (src:Asset {classification: 'EXTERNAL'}) " +
           "MATCH (target:Asset {classification: 'INTERNAL'}) " +
           "MATCH path = shortestPath((src)-[*..10]->(target)) " +
           "RETURN path")
    List<Object> findAttackPathsToInternal();
}
