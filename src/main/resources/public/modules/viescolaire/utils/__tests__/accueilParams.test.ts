import {findRequestedStructure, PRESENCES_FILTER_KEY, translatePresencesFilter} from '../accueilParams';

describe('translatePresencesFilter', () => {
    it('translates the stable presences key into the tab title', () => {
        expect(translatePresencesFilter(PRESENCES_FILTER_KEY, 'Presences')).toEqual('Presences');
    });

    it('does not rewrite an already translated filter', () => {
        expect(translatePresencesFilter('Presences', 'Presences')).toBeNull();
    });

    it('does not rewrite another tab filter', () => {
        expect(translatePresencesFilter('Evaluations', 'Presences')).toBeNull();
    });

    it('does not rewrite a missing filter', () => {
        expect(translatePresencesFilter(null, 'Presences')).toBeNull();
    });
});

describe('findRequestedStructure', () => {
    const structures = [{id: 'a', name: 'A'}, {id: 'b', name: 'B'}];

    it('returns the requested structure when the user belongs to it', () => {
        expect(findRequestedStructure(structures, 'b')).toEqual({id: 'b', name: 'B'});
    });

    it('returns undefined for an unknown structure', () => {
        expect(findRequestedStructure(structures, 'unknown')).toBeUndefined();
    });

    it('returns undefined when no structure is requested', () => {
        expect(findRequestedStructure(structures, null)).toBeUndefined();
    });
});
