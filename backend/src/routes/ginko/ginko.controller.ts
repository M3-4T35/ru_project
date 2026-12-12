import { Request, Response } from 'express';
import NodeCache from 'node-cache';
import logger from '../../utils/logger.js';
import { getNomsArrets, getTempsLieu } from './ginko.service.js';

const cache = new NodeCache({ stdTTL: 60 }); // 1 minute // TODO : faire un service de cache

const getSchedules = async (req: Request, res: Response) => {
    try {
        const lieu = req.query.lieu as string;
        if (!lieu || lieu.length === 0) {
            logger.error('Le lieu est vide');
            return res.status(400).json({ error: 'Le lieu est vide' });
        }
        const cachedData = cache.get(lieu);
        if (cachedData) {
            logger.info(`Données récupérées depuis le cache pour le lieu : ${lieu}`);
            return res.json(cachedData);
        }

        const result = await getTempsLieu(lieu);
        cache.set(lieu, result);
        return res.json(result);
    } catch (err: unknown) {
        logger.error('Impossible de récupérer les horaires : ', err);
        return res.status(500).json({ error: 'Impossible de récupérer les horaires' });
    }
};

// La liste des arrêts change rarement : cache d'une journée
const arretsCache = new NodeCache({ stdTTL: 24 * 60 * 60 });

const getArrets = async (_req: Request, res: Response) => {
    try {
        let arrets = arretsCache.get<string[]>('arrets');
        if (!arrets) {
            arrets = await getNomsArrets();
            arretsCache.set('arrets', arrets);
        }
        return res.json({ arrets });
    } catch (err: unknown) {
        logger.error('Impossible de récupérer la liste des arrêts : ', err);
        return res.status(500).json({ error: 'Impossible de récupérer la liste des arrêts' });
    }
};

export { getSchedules, getArrets, arretsCache };
