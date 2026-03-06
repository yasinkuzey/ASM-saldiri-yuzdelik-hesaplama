declare module 'react-cytoscapejs' {
    import { Component, CSSProperties } from 'react';
    import { Core, ElementDefinition, LayoutOptions, Stylesheet } from 'cytoscape';

    interface CytoscapeComponentProps {
        id?: string;
        cy?: (cy: Core) => void;
        elements: ElementDefinition[];
        style?: CSSProperties;
        layout?: LayoutOptions;
        stylesheet?: Stylesheet[];
        className?: string;
        minZoom?: number;
        maxZoom?: number;
        zoom?: number;
        pan?: { x: number; y: number };
        boxSelectionEnabled?: boolean;
        autoungrabify?: boolean;
        autounselectify?: boolean;
    }

    export default class CytoscapeComponent extends Component<CytoscapeComponentProps> { }
}
