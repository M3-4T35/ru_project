import { parseMenuHtml } from './ru.service.js';

// Extrait réel du flux CROUS du RU Lumière (r135), 14/12/2026
const LUMIERE = '<h2>midi</h2><h4>Fromage /  dessert</h4><ul class="liste-plats"><li>menu non communiqué</li></ul>'
    + '<h4>Cuisine traditionnelle</h4><ul class="liste-plats"><li>AIGUILLETTES DE POULET SC AIGRE DOUCE</li><li></li><li>RIZ PILAFF</li></ul>'
    + '<h4>Menu végétarien</h4><ul class="liste-plats"><li>CURRY POTIRON /POIS</li></ul>'
    + '<h4>Entrées</h4><ul class="liste-plats"><li>menu non communiqué</li></ul>'
    + '<h4>MENU CONSEIL  votre menu équilibré</h4><ul class="liste-plats"><li>Betterave rouge</li><li>Chèvre</li></ul>'
    + '<h4>Grill</h4><ul class="liste-plats"><li>PILONS DE POULET</li></ul>'
    + '<h4>Pizza</h4><ul class="liste-plats"><li>menu non communiqué</li></ul>'
    + '<h2>soir</h2><h4>Plats principaux</h4><ul class="liste-plats"><li>menu non communiqué</li></ul>';

describe('parseMenuHtml', () => {
    it('garde toutes les sections, dans l\'ordre du flux, par repas', () => {
        const repas = parseMenuHtml(LUMIERE);
        expect(repas.map(r => r.nom)).toEqual(['Déjeuner', 'Dîner']);
        expect(repas[0].sections.map(s => s.titre)).toEqual([
            'Fromage / dessert',
            'Cuisine traditionnelle',
            'Menu végétarien',
            'Entrées',
            'MENU CONSEIL votre menu équilibré',
            'Grill',
            'Pizza',
        ]);
        expect(repas[1].sections).toEqual([{ titre: 'Plats principaux', plats: 'menu non communiqué' }]);
    });

    it('ignore les plats vides et garde « menu non communiqué » tel quel', () => {
        const [dejeuner] = parseMenuHtml(LUMIERE);
        expect(dejeuner.sections[1].plats).toEqual(['AIGUILLETTES DE POULET SC AIGRE DOUCE', 'RIZ PILAFF']);
        expect(dejeuner.sections[0].plats).toBe('menu non communiqué');
    });

    it('décode les entités HTML et normalise les espaces', () => {
        const [r] = parseMenuHtml('<h2>matin</h2><h4>Caf&amp;  dessert</h4><ul><li>Pain  au chocolat &quot;maison&quot;</li><li>Jus d&#039;orange</li></ul>');
        expect(r.nom).toBe('Petit-déjeuner');
        expect(r.sections[0]).toEqual({ titre: 'Caf& dessert', plats: ['Pain au chocolat "maison"', 'Jus d\'orange'] });
    });

    it('accepte des sections sans repas précisé', () => {
        expect(parseMenuHtml('<h4>Plats</h4><ul><li>Pâtes</li></ul>')).toEqual([
            { nom: '', sections: [{ titre: 'Plats', plats: ['Pâtes'] }] },
        ]);
    });
});
