/** Plats d'une section : la liste, ou le libellé CROUS quand rien n'est publié. */
export type Plats = string[] | 'menu non communiqué';

/** Une section du menu, telle que publiée par le CROUS (« Grill », « Menu végétarien »...). */
export interface MenuSection {
    titre: string;
    plats: Plats;
}

/** Un repas de la journée (« Déjeuner », « Dîner »...) et ses sections, dans l'ordre du flux. */
export interface Repas {
    /** Libellé affiché ; vide si le flux ne précise pas de repas. */
    nom: string;
    sections: MenuSection[];
}

export interface Menu {
    date: string;
    repas: Repas[];
}

export type MenuResponse = Menu | { fermeture: string; date: string };

// Type pour les objets <menu> du XML
export interface MenuXml {
    $: {
        date: string;
    };
    _: string; // Contenu HTML sous forme de chaîne
}
