import axios, { AxiosResponse } from 'axios';
import logger from '../../utils/logger.js';
import { TempsInfo } from '../../interfaces/tempsInfo.js';
import { requireEnv } from '../../config.js';

const apiUrl = 'https://api.ginko.voyage';
const apiKey = requireEnv('GINKO_API_KEY');

const getTempsLieu = async (lieu: string) => {
    try {
        /**
             * Sends a POST request to the specified API endpoint to get the temperature of a location.
             *
             * @constant {AxiosResponse} response - The response from the API call.
             * @param {string} apiUrl - The base URL of the API.
             * @param {string} apiKey - The API key for authentication.
             * @param {string} lieu - The name of the location to get the temperature for.
             * @returns {Promise<AxiosResponse>} - A promise that resolves to the response from the API.
             */
        const response: AxiosResponse = await axios.post(apiUrl + '/TR/getTempsLieu.do', null, {
            params: {
                apiKey: apiKey,
                nom: lieu,
            },
        });

        if (response.status !== 200 && response.data['ok'] == false) {
            logger.error(response.data['msg']);
            throw new Error(response.data['msg']);
        }

        const infos = { nomExact: response.data['objets']['nomExact'], listeTemps: response.data['objets']['listeTemps'] as TempsInfo[] };
        const result = transformResponse(infos.nomExact, infos.listeTemps);
        logger.info('Horaires récupérés : %o', result);

        return result;
    } catch (error) {
        logger.error('Erreur lors de la récupération des horaires : %o', error);
        throw new Error(`Erreur lors de la récupération des horaires pour ${lieu}`, { cause: error });
    }
};

const transformResponse = (nomExact: string, listeTemps: TempsInfo[]) => {
    if (!nomExact) {
        throw new Error('Le nom exact est vide');
    }

    if (!listeTemps || listeTemps.length === 0) {
        throw new Error('Aucun temps trouvé');
    }
    const lignes: { [numLignePublic: string]: { [destination: string]: string[] } } = {};

    listeTemps.forEach(({ temps, numLignePublic, destination }) => {
    // Vérifier si la ligne existe déjà dans l'objet
        if (!lignes[numLignePublic]) {
            lignes[numLignePublic] = {};
        }

        // Vérifier si la destination existe déjà pour cette ligne
        if (!lignes[numLignePublic][destination]) {
            lignes[numLignePublic][destination] = [];
        }

        // Ajouter le temps à la destination correspondante
        lignes[numLignePublic][destination].push(temps);
    });

    if (Object.keys(lignes).length === 0) {
        // Si aucune ligne n'est trouvée, on lève une erreur
        throw new Error('Aucune ligne trouvée');
    }

    const result = {
        nomExact,
        lignes,
    };

    logger.info('Horaires récupérés : %o', result);

    return result;
};

/**
 * Noms des arrêts du réseau Ginko (Besançon), sans doublons et triés.
 * Le flux liste un arrêt physique par sens de circulation : on dédoublonne
 * par nom, qui est ce qu'attend getTempsLieu.
 */
const getNomsArrets = async (): Promise<string[]> => {
    const response: AxiosResponse = await axios.post(apiUrl + '/DR/getArrets.do', null, {
        params: { apiKey },
        timeout: 15000,
    });
    if (response.status !== 200 || response.data?.ok === false || !Array.isArray(response.data?.objets)) {
        throw new Error(`Liste des arrêts Ginko indisponible : ${response.data?.msg ?? response.status}`);
    }
    const noms = new Set<string>();
    for (const arret of response.data.objets as Array<{ nom?: unknown }>) {
        if (typeof arret.nom === 'string' && arret.nom.trim()) noms.add(arret.nom.trim());
    }
    return [...noms].sort((a, b) => a.localeCompare(b, 'fr', { sensitivity: 'base' }));
};

export { getTempsLieu, getNomsArrets };
