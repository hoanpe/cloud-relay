// Small counter fixtures. They never enter a hardware report.
import assert from 'node:assert/strict';
import {analyze,stats,readTable} from '../tools/run-stats.mjs';

assert.equal(stats([-1,null,NaN]),null);
assert.equal(stats([1,2,3,4,5]).p50,3);
const input='elapsed_ms,decoded,fps,codec\r\n0,901,30,H264\r\n1000,931,29,H264\r\n2000,2,,VP8\r\n3000,31,29,VP8\r\n';
const rows=readTable(input);
assert.equal(rows[2].fps,null);
assert.equal(rows[0].codec,'H264');
const report=analyze(rows,['fps'],['decoded']);
assert.equal(report.samples,4);
assert.equal(report.spanSeconds,3);
assert.equal(report.decoded.resets,1);
assert.equal(report.decoded.diff,59);
assert.equal(report.decoded.spanSeconds,2);
assert.equal(report.decoded.perSecond,29.5);
assert.equal(report.fps.n,3);
assert.equal(analyze([],[],[]),null);
console.log('Coverage, missing samples and reset-aware rates passed.');
