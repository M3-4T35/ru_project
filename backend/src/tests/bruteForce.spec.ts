import request from 'supertest';
import { MongoMemoryServer } from 'mongodb-memory-server';
import mongoose from 'mongoose';
import app, { setupRoutes } from '../app.js';
import logger from '../utils/logger.js';
import { lockedFor, MAX_FAILURES, recordFailure, recordSuccess, resetLoginAttempts, WINDOW_MS } from '../utils/loginAttempts.js';

describe('loginAttempts (blocage par compte)', () => {
    beforeEach(() => resetLoginAttempts());

    it('bloque après MAX_FAILURES échecs, insensible à la casse', () => {
        const t0 = 1_000_000;
        for (let i = 0; i < MAX_FAILURES - 1; i++) recordFailure('Alice', t0);
        expect(lockedFor('alice', t0)).toBe(0);
        recordFailure('ALICE', t0);
        expect(lockedFor('alice', t0)).toBe(WINDOW_MS / 1000);
    });

    it('débloque à la fin de la fenêtre et après un succès', () => {
        const t0 = 1_000_000;
        for (let i = 0; i < MAX_FAILURES; i++) recordFailure('bob', t0);
        expect(lockedFor('bob', t0 + WINDOW_MS)).toBe(0);
        for (let i = 0; i < 3; i++) recordFailure('carol', t0);
        recordSuccess('carol');
        for (let i = 0; i < MAX_FAILURES - 1; i++) recordFailure('carol', t0);
        expect(lockedFor('carol', t0)).toBe(0);
    });
});

describe('POST /api/auth/login (anti-brute-force)', () => {
    let mongoServer: MongoMemoryServer;

    beforeAll(async () => {
        logger.info = jest.fn();
        logger.error = jest.fn();
        // Comme en production derrière le proxy : l'IP vient de X-Forwarded-For
        app.set('trust proxy', 1);
        setupRoutes(app);
        mongoServer = await MongoMemoryServer.create();
        await mongoose.connect(mongoServer.getUri());
    });

    afterAll(async () => {
        await mongoose.disconnect();
        await mongoServer.stop();
    });

    beforeEach(() => resetLoginAttempts());

    it('répond 401 identique pour un compte inconnu et un mauvais mot de passe', async () => {
        await request(app).post('/api/auth/register').set('X-Forwarded-For', '10.0.0.1')
            .send({ username: 'victime', password: 'bonmotdepasse' });

        const inconnu = await request(app).post('/api/auth/login').set('X-Forwarded-For', '10.0.0.2')
            .send({ username: 'personne', password: 'nimporte' });
        const mauvais = await request(app).post('/api/auth/login').set('X-Forwarded-For', '10.0.0.2')
            .send({ username: 'victime', password: 'mauvais' });

        expect(inconnu.statusCode).toBe(401);
        expect(mauvais.statusCode).toBe(401);
        expect(inconnu.body).toEqual(mauvais.body);
    });

    it('bloque le compte après 10 échecs, même depuis des IP différentes', async () => {
        for (let i = 0; i < MAX_FAILURES; i++) {
            const res = await request(app).post('/api/auth/login').set('X-Forwarded-For', `10.1.0.${i}`)
                .send({ username: 'victime', password: `essai${i}` });
            expect(res.statusCode).toBe(401);
        }
        // Même le bon mot de passe est refusé pendant le blocage
        const bloque = await request(app).post('/api/auth/login').set('X-Forwarded-For', '10.1.1.1')
            .send({ username: 'victime', password: 'bonmotdepasse' });
        expect(bloque.statusCode).toBe(429);
        expect(Number(bloque.headers['retry-after'])).toBeGreaterThan(0);
    });

    it('limite chaque IP à 10 tentatives par 15 minutes', async () => {
        for (let i = 0; i < 10; i++) {
            const res = await request(app).post('/api/auth/login').set('X-Forwarded-For', '10.9.9.9')
                .send({ username: `compte${i}`, password: 'x' });
            expect(res.statusCode).not.toBe(429);
        }
        const res = await request(app).post('/api/auth/login').set('X-Forwarded-For', '10.9.9.9')
            .send({ username: 'autre', password: 'x' });
        expect(res.statusCode).toBe(429);
    });
});
