import request from 'supertest';
import express from 'express';
import axios from 'axios';
import logger from '../../utils/logger.js';
import ginkoRoutes from './ginko.routes.js';
import { arretsCache } from './ginko.controller.js';

jest.mock('axios');
const mockedAxios = axios as jest.Mocked<typeof axios>;

const app = express().use('/api/ginko', ginkoRoutes);

describe('GET /api/ginko/arrets', () => {
    beforeAll(() => {
        logger.info = jest.fn();
        logger.error = jest.fn();
    });

    beforeEach(() => {
        mockedAxios.post.mockReset();
        arretsCache.flushAll();
    });

    it('renvoie les noms sans doublons, triés, et met en cache', async () => {
        mockedAxios.post.mockResolvedValue({
            status: 200,
            data: {
                ok: true,
                objets: [
                    { id: 'A1', nom: 'Crous Université' },
                    { id: 'A2', nom: 'Brulard' },
                    { id: 'A3', nom: 'Crous Université' },
                    { id: 'A4', nom: '4 Vents' },
                    { id: 'A5', nom: 'Église' },
                ],
            },
        });

        const res = await request(app).get('/api/ginko/arrets');
        expect(res.statusCode).toBe(200);
        expect(res.body.arrets).toEqual(['4 Vents', 'Brulard', 'Crous Université', 'Église']);

        await request(app).get('/api/ginko/arrets');
        expect(mockedAxios.post).toHaveBeenCalledTimes(1);
    });

    it('renvoie 500 si Ginko répond une erreur', async () => {
        mockedAxios.post.mockResolvedValue({ status: 200, data: { ok: false, msg: 'clé invalide' } });
        const res = await request(app).get('/api/ginko/arrets');
        expect(res.statusCode).toBe(500);
    });
});
