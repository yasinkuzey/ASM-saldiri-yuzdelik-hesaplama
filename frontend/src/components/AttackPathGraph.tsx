'use client';
import React, { useEffect, useState } from 'react';
import CytoscapeComponent from 'react-cytoscapejs';
import { api } from '@/lib/api';

const AttackPathGraph = () => {
    const [elements, setElements] = useState<any[]>([]);
    const [loading, setLoading] = useState(true);

    useEffect(() => {
        const fetchData = async () => {
            try {
                const paths = await api.getAttackPaths();
                // Simple conversion from Neo4j/JSON to Cytoscape elements
                const nodes: any[] = [];
                const edges: any[] = [];

                // This is a simplified mapper for demonstration
                // Normally you'd iterate through the Neo4j path object
                paths.forEach((path: any) => {
                    // Mapping logic here...
                });

                // Placeholder elements if empty
                if (nodes.length === 0) {
                    nodes.push({ data: { id: 'ext', label: 'Internet (External)' }, position: { x: 100, y: 100 } });
                    nodes.push({ data: { id: 'srv', label: 'Web Server (Compromised)' }, position: { x: 300, y: 100 } });
                    nodes.push({ data: { id: 'db', label: 'Database (Target)' }, position: { x: 500, y: 100 } });
                    edges.push({ data: { source: 'ext', target: 'srv', label: 'Exploit CVE-2021-41773' } });
                    edges.push({ data: { source: 'srv', target: 'db', label: 'Pivot to Internal' } });
                }

                setElements([...nodes, ...edges]);
            } catch (err) {
                console.error('Failed to fetch attack paths:', err);
            } finally {
                setLoading(false);
            }
        };
        fetchData();
    }, []);

    const layout = { name: 'grid' };

    if (loading) return <div className="p-8 text-gray-500">Analiz ediliyor...</div>;

    return (
        <div className="glass-card p-6 min-h-[400px]">
            <h2 className="text-xl font-bold mb-6 flex items-center gap-2">
                <span className="text-red-500">⚡</span> Aktif Saldırı Yolları
            </h2>
            <div className="bg-black/20 rounded-xl overflow-hidden border border-gray-800">
                <CytoscapeComponent
                    elements={elements}
                    style={{ width: '100%', height: '400px' }}
                    layout={layout}
                    cy={(cy) => {
                        cy.style([
                            {
                                selector: 'node',
                                style: {
                                    'background-color': '#3b82f6',
                                    'label': 'data(label)',
                                    'color': '#fff',
                                    'font-size': '12px',
                                    'text-valign': 'center',
                                    'text-halign': 'center',
                                    'width': '100px',
                                    'height': '40px',
                                    'shape': 'round-rectangle'
                                }
                            },
                            {
                                selector: 'edge',
                                style: {
                                    'width': 3,
                                    'line-color': '#ef4444',
                                    'target-arrow-color': '#ef4444',
                                    'target-arrow-shape': 'triangle',
                                    'curve-style': 'bezier',
                                    'label': 'data(label)',
                                    'font-size': '10px',
                                    'color': '#9ca3af',
                                    'text-margin-y': -10
                                }
                            }
                        ]);
                    }}
                />
            </div>
        </div>
    );
};

export default AttackPathGraph;
