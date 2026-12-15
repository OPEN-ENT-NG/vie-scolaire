/**
 * Language-independent value of the `filter` query param opening the Presences tab,
 * used by links coming from other applications (e.g. the Presences navigation menu).
 */
export const PRESENCES_FILTER_KEY: string = 'presences';

/**
 * Returns the translated tab filter to use instead of the stable `presences` key,
 * or null when the filter does not need to be rewritten.
 */
export function translatePresencesFilter(filter: string, presencesTitle: string): string | null {
    return filter === PRESENCES_FILTER_KEY ? presencesTitle : null;
}

/**
 * Returns the structure matching the requested id among the user's structures, or undefined.
 */
export function findRequestedStructure<T extends { id: string }>(structures: T[], structureId: string): T | undefined {
    if (!structureId || !structures) return undefined;
    return structures.find((structure: T) => structure.id === structureId);
}
