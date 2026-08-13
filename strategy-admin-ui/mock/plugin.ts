import type { Plugin } from 'vite';
import { db } from './data';

function ok(data: unknown) {
  return { code: 0, message: 'ok', data };
}

function send(res: any, data: unknown) {
  res.setHeader('Content-Type', 'application/json');
  res.end(JSON.stringify(ok(data)));
}

function readBody(req: any): Promise<any> {
  return new Promise((resolve) => {
    let body = '';
    req.on('data', (chunk: string) => (body += chunk));
    req.on('end', () => {
      try { resolve(body ? JSON.parse(body) : {}); }
      catch { resolve({}); }
    });
  });
}

export function mockPlugin(): Plugin {
  return {
    name: 'vite-plugin-mock',
    configureServer(server) {
      server.middlewares.use(async (req, res, next) => {
        const url = req.url || '';
        if (!url.startsWith('/strategy-admin/api/')) return next();

        const path = url.replace('/strategy-admin', '').split('?')[0];
        const method = req.method || 'GET';
        const body = method !== 'GET' && method !== 'DELETE' ? await readBody(req) : {};

        // --- Strategy APIs ---
        // GET /api/strategies
        if (path === '/api/strategies' && method === 'GET') {
          const u = new URL(url, 'http://localhost');
          const scene = u.searchParams.get('scene');
          const data = scene ? db.strategies.filter((s) => s.scene === scene) : db.strategies;
          return send(res, data);
        }

        // GET /api/strategies/:id
        let m = path.match(/^\/api\/strategies\/([^/]+)$/);
        if (m && method === 'GET') {
          const dto = db.strategyDTOs[m[1]];
          if (dto) return send(res, dto);
          const s = db.strategies.find((s) => s.strategyId === m[1]);
          if (s) return send(res, { strategy: s, nodes: [], edges: [] });
          res.statusCode = 404; return send(res, null);
        }

        // POST /api/strategies
        if (path === '/api/strategies' && method === 'POST') {
          const dto = body;
          dto.strategy.status = 'DRAFT';
          dto.strategy.currentVersion = 0;
          dto.strategy.createdBy = 'admin';
          dto.strategy.updatedBy = 'admin';
          dto.strategy.createdAt = new Date().toISOString();
          dto.strategy.updatedAt = new Date().toISOString();
          db.strategies.push(dto.strategy);
          (db.strategyDTOs as any)[dto.strategy.strategyId] = dto;
          return send(res, dto);
        }

        // PUT /api/strategies/:id
        m = path.match(/^\/api\/strategies\/([^/]+)$/);
        if (m && method === 'PUT') {
          const id = m[1];
          const dto = body;
          const idx = db.strategies.findIndex((s) => s.strategyId === id);
          if (idx >= 0) {
            db.strategies[idx] = { ...db.strategies[idx], ...dto.strategy, updatedAt: new Date().toISOString() };
            dto.strategy = db.strategies[idx];
          }
          (db.strategyDTOs as any)[id] = dto;
          return send(res, dto);
        }

        // DELETE /api/strategies/:id
        m = path.match(/^\/api\/strategies\/([^/]+)$/);
        if (m && method === 'DELETE') {
          const id = m[1];
          const idx = db.strategies.findIndex((s) => s.strategyId === id);
          if (idx >= 0) {
            db.strategies[idx].status = 'ARCHIVED';
            db.strategies[idx].updatedAt = new Date().toISOString();
          }
          return send(res, null);
        }

        // POST /api/strategies/:id/publish
        m = path.match(/^\/api\/strategies\/([^/]+)\/publish$/);
        if (m && method === 'POST') {
          const id = m[1];
          const s = db.strategies.find((s) => s.strategyId === id);
          if (s) {
            s.currentVersion += 1;
            s.status = 'PUBLISHED';
            s.updatedAt = new Date().toISOString();
            const ver = { id: Date.now(), strategyId: id, version: s.currentVersion, snapshot: '{}', changeDescription: '发布', createdBy: 'admin', createdAt: new Date().toISOString() };
            db.versions.push(ver);
            db.auditLogs.push({ id: Date.now(), strategyId: id, action: 'PUBLISH', operator: 'admin', fromVersion: s.currentVersion - 1, toVersion: s.currentVersion, detail: '发布', createdAt: new Date().toISOString() });
            return send(res, ver);
          }
          res.statusCode = 404; return send(res, null);
        }

        // POST /api/strategies/:id/rollback/:version
        m = path.match(/^\/api\/strategies\/([^/]+)\/rollback\/(\d+)$/);
        if (m && method === 'POST') {
          const id = m[1]; const ver = Number(m[2]);
          const s = db.strategies.find((s) => s.strategyId === id);
          if (s) {
            s.currentVersion = ver;
            s.status = 'PUBLISHED';
            s.updatedAt = new Date().toISOString();
            db.auditLogs.push({ id: Date.now(), strategyId: id, action: 'ROLLBACK', operator: 'admin', fromVersion: s.currentVersion, toVersion: ver, detail: `回滚到v${ver}`, createdAt: new Date().toISOString() });
          }
          return send(res, null);
        }

        // POST /api/strategies/:id/validate
        m = path.match(/^\/api\/strategies\/([^/]+)\/validate$/);
        if (m && method === 'POST') return send(res, { valid: true, errors: [] });

        // POST /api/strategies/:id/preview
        m = path.match(/^\/api\/strategies\/([^/]+)\/preview$/);
        if (m && method === 'POST') return send(res, { result: 'PASS', riskScore: 35, nodeResults: [] });

        // --- Version APIs ---
        // GET /api/versions/:strategyId
        m = path.match(/^\/api\/versions\/([^/]+)$/);
        if (m && method === 'GET') {
          const data = db.versions.filter((v) => v.strategyId === m[1]);
          return send(res, data);
        }

        // GET /api/versions/:strategyId/:version
        m = path.match(/^\/api\/versions\/([^/]+)\/(\d+)$/);
        if (m && method === 'GET') {
          const data = db.versions.find((v) => v.strategyId === m[1] && v.version === Number(m[2]));
          return send(res, data || null);
        }

        // GET /api/versions/:strategyId/diff/:v1/:v2
        m = path.match(/^\/api\/versions\/([^/]+)\/diff\/(\d+)\/(\d+)$/);
        if (m && method === 'GET') {
          const diff = {
            strategyId: m[1],
            fromVersion: Number(m[2]),
            toVersion: Number(m[3]),
            changes: [
              { type: 'NODE_CONFIG_CHANGED', detail: '节点 rule_high_risk 配置变更', nodeId: 'rule_high_risk', oldConfig: '{"ruleSetId":"rs_high_risk_v1"}', newConfig: '{"ruleSetId":"rs_high_risk_v2"}' },
              { type: 'EDGE_ADDED', detail: '新增边 e5: rule_high_risk -> action_review' },
              { type: 'NODE_ADDED', detail: '新增节点 action_review', nodeId: 'action_review' },
            ],
          };
          return send(res, diff);
        }

        // GET /api/audit/:strategyId
        m = path.match(/^\/api\/audit\/([^/]+)$/);
        if (m && method === 'GET') {
          const data = db.auditLogs.filter((a) => a.strategyId === m[1]);
          return send(res, data);
        }

        // --- Gray APIs ---
        // GET /api/gray?strategyId=xxx
        if (path === '/api/gray' && method === 'GET') {
          const u = new URL(url, 'http://localhost');
          const sid = u.searchParams.get('strategyId');
          const data = sid ? db.grayReleases.filter((g) => g.strategyId === sid) : db.grayReleases;
          return send(res, data);
        }

        // POST /api/gray/start
        if (path === '/api/gray/start' && method === 'POST') {
          const g = { id: Date.now(), grayId: `gray_${Date.now().toString().slice(-6)}`, status: 'RUNNING', startedAt: new Date().toISOString(), createdBy: 'admin', createdAt: new Date().toISOString(), ...body };
          db.grayReleases.push(g);
          const s = db.strategies.find((s) => s.strategyId === body.strategyId);
          if (s) { s.status = 'GRAY'; s.updatedAt = new Date().toISOString(); }
          return send(res, g);
        }

        // GET /api/gray/:grayId
        m = path.match(/^\/api\/gray\/([^/]+)$/);
        if (m && method === 'GET') {
          const data = db.grayReleases.find((g) => g.grayId === m[1]);
          return send(res, data || null);
        }

        // PUT /api/gray/:grayId/adjust
        m = path.match(/^\/api\/gray\/([^/]+)\/adjust$/);
        if (m && method === 'PUT') {
          const g = db.grayReleases.find((g) => g.grayId === m[1]);
          if (g) g.grayPercent = body.grayPercent;
          return send(res, g);
        }

        // POST /api/gray/:grayId/complete
        m = path.match(/^\/api\/gray\/([^/]+)\/complete$/);
        if (m && method === 'POST') {
          const g = db.grayReleases.find((g) => g.grayId === m[1]);
          if (g) { g.status = 'COMPLETED'; g.completedAt = new Date().toISOString(); }
          const s = db.strategies.find((s) => s.strategyId === g?.strategyId);
          if (s) { s.status = 'PUBLISHED'; s.currentVersion = g.toVersion; }
          return send(res, null);
        }

        // POST /api/gray/:grayId/rollback
        m = path.match(/^\/api\/gray\/([^/]+)\/rollback$/);
        if (m && method === 'POST') {
          const g = db.grayReleases.find((g) => g.grayId === m[1]);
          if (g) { g.status = 'ROLLED_BACK'; g.completedAt = new Date().toISOString(); }
          const s = db.strategies.find((s) => s.strategyId === g?.strategyId);
          if (s) { s.status = 'PUBLISHED'; s.currentVersion = g.fromVersion; }
          return send(res, null);
        }

        // --- Experiment APIs ---
        // GET /api/experiments
        if (path === '/api/experiments' && method === 'GET') {
          const u = new URL(url, 'http://localhost');
          const sid = u.searchParams.get('strategyId');
          const data = sid ? db.experiments.filter((e) => e.strategyId === sid) : db.experiments;
          return send(res, data);
        }

        // POST /api/experiments
        if (path === '/api/experiments' && method === 'POST') {
          const exp = { id: Date.now(), status: 'DRAFT', createdBy: 'admin', createdAt: new Date().toISOString(), ...body };
          db.experiments.push(exp);
          return send(res, exp);
        }

        // GET /api/experiments/:id
        m = path.match(/^\/api\/experiments\/([^/]+)$/);
        if (m && method === 'GET') {
          const data = db.experiments.find((e) => e.experimentId === m[1]);
          return send(res, data || null);
        }

        // POST /api/experiments/:id/start
        m = path.match(/^\/api\/experiments\/([^/]+)\/start$/);
        if (m && method === 'POST') {
          const e = db.experiments.find((e) => e.experimentId === m[1]);
          if (e) { e.status = 'RUNNING'; e.startTime = e.startTime || new Date().toISOString(); }
          return send(res, null);
        }

        // POST /api/experiments/:id/pause
        m = path.match(/^\/api\/experiments\/([^/]+)\/pause$/);
        if (m && method === 'POST') {
          const e = db.experiments.find((e) => e.experimentId === m[1]);
          if (e) e.status = 'PAUSED';
          return send(res, null);
        }

        // POST /api/experiments/:id/complete
        m = path.match(/^\/api\/experiments\/([^/]+)\/complete$/);
        if (m && method === 'POST') {
          const e = db.experiments.find((e) => e.experimentId === m[1]);
          if (e) { e.status = 'COMPLETED'; e.endTime = e.endTime || new Date().toISOString(); }
          return send(res, null);
        }

        // GET /api/experiments/:id/report
        m = path.match(/^\/api\/experiments\/([^/]+)\/report$/);
        if (m && method === 'GET') {
          const report = { ...db.experimentReport, experimentId: m[1] };
          const e = db.experiments.find((e) => e.experimentId === m[1]);
          if (e) { report.name = e.name; report.status = e.status; }
          return send(res, report);
        }

        // --- Rule Set APIs ---
        // GET /api/rule-sets
        if (path === '/api/rule-sets' && method === 'GET') {
          const u = new URL(url, 'http://localhost');
          const scene = u.searchParams.get('scene');
          const data = scene ? db.ruleSets.filter((rs) => rs.scene === scene) : db.ruleSets;
          return send(res, data);
        }

        // GET /api/rule-sets/:id
        m = path.match(/^\/api\/rule-sets\/([^/]+)$/);
        if (m && method === 'GET') {
          const data = db.ruleSets.find((rs) => rs.ruleSetId === m[1]);
          if (data) return send(res, data);
          res.statusCode = 404; return send(res, null);
        }

        // POST /api/rule-sets
        if (path === '/api/rule-sets' && method === 'POST') {
          const rs = { id: Date.now(), status: 'DRAFT', createdBy: 'admin', updatedBy: 'admin', createdAt: new Date().toISOString(), updatedAt: new Date().toISOString(), ...body };
          db.ruleSets.push(rs);
          return send(res, rs);
        }

        // PUT /api/rule-sets/:id
        m = path.match(/^\/api\/rule-sets\/([^/]+)$/);
        if (m && method === 'PUT') {
          const id = m[1];
          const idx = db.ruleSets.findIndex((rs) => rs.ruleSetId === id);
          if (idx >= 0) {
            db.ruleSets[idx] = { ...db.ruleSets[idx], ...body, updatedAt: new Date().toISOString() };
          }
          return send(res, db.ruleSets[idx]);
        }

        // DELETE /api/rule-sets/:id
        m = path.match(/^\/api\/rule-sets\/([^/]+)$/);
        if (m && method === 'DELETE') {
          const id = m[1];
          const idx = db.ruleSets.findIndex((rs) => rs.ruleSetId === id);
          if (idx >= 0) {
            db.ruleSets[idx].status = 'DISABLED';
            db.ruleSets[idx].updatedAt = new Date().toISOString();
          }
          return send(res, null);
        }

        // POST /api/rule-sets/:id/activate
        m = path.match(/^\/api\/rule-sets\/([^/]+)\/activate$/);
        if (m && method === 'POST') {
          const id = m[1];
          const rs = db.ruleSets.find((rs) => rs.ruleSetId === id);
          if (rs) { rs.status = 'ACTIVE'; rs.updatedAt = new Date().toISOString(); }
          return send(res, null);
        }

        // GET /api/rule-sets/:id/rules
        m = path.match(/^\/api\/rule-sets\/([^/]+)\/rules$/);
        if (m && method === 'GET') {
          const data = db.rules.filter((r) => r.ruleSetId === m[1]);
          return send(res, data);
        }

        // POST /api/rule-sets/:id/rules/:ruleId
        m = path.match(/^\/api\/rule-sets\/([^/]+)\/rules\/([^/]+)$/);
        if (m && method === 'POST') {
          const rule = db.rules.find((r) => r.ruleId === m[2]);
          if (rule) { rule.ruleSetId = m[1]; rule.updatedAt = new Date().toISOString(); }
          return send(res, null);
        }

        // DELETE /api/rule-sets/:id/rules/:ruleId
        m = path.match(/^\/api\/rule-sets\/([^/]+)\/rules\/([^/]+)$/);
        if (m && method === 'DELETE') {
          const rule = db.rules.find((r) => r.ruleId === m[2]);
          if (rule) { rule.ruleSetId = undefined; rule.updatedAt = new Date().toISOString(); }
          return send(res, null);
        }

        // --- Rule APIs ---
        // GET /api/rules
        if (path === '/api/rules' && method === 'GET') {
          return send(res, db.rules);
        }

        // POST /api/rules/reload
        m = path.match(/^\/api\/rules\/reload$/);
        if (m && method === 'POST') return send(res, null);

        // Fallback
        res.statusCode = 404;
        res.setHeader('Content-Type', 'application/json');
        res.end(JSON.stringify({ code: 404, message: `Mock not found: ${method} ${path}`, data: null }));
      });
    },
  };
}
