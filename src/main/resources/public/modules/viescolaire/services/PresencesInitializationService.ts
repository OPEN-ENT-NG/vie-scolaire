import {Me} from 'entcore';
import {http} from 'entcore-toolkit';

const PRESENCES_STRUCTURE_PREFERENCE: string = 'presences.structure';

export const presencesInitializationService = {
    async reset(structureId: string): Promise<void> {
        await http.delete(`/viescolaire/structures/${structureId}/initialization`);
    },

    async canReset(structureId: string): Promise<boolean> {
        try {
            await http.get(`/viescolaire/structures/${structureId}/initialization/reset/right`);
            return true;
        } catch (err) {
            return false;
        }
    },

    async selectPresencesStructure(structure: { id: string, name: string }): Promise<void> {
        if (!Me.preferences[PRESENCES_STRUCTURE_PREFERENCE]) {
            await Me.savePreference(PRESENCES_STRUCTURE_PREFERENCE);
            await Me.preference(PRESENCES_STRUCTURE_PREFERENCE);
        }
        Me.preferences[PRESENCES_STRUCTURE_PREFERENCE] = {id: structure.id, name: structure.name};
        await Me.savePreference(PRESENCES_STRUCTURE_PREFERENCE);
    }
};
