// House Hero original model kit. Run with Node 20+, no packages required.
// Geometry in local Y-up coordinates. One indexed mesh per material.
import { writeFileSync, mkdirSync } from "node:fs";
const out = new URL("../app/src/main/assets/mini/", import.meta.url);
mkdirSync(out, { recursive: true });
const { sin, cos, PI, sign, abs, pow, hypot } = Math;
const unit = (a) => a.map((v) => v / (hypot(...a) || 1));
const rotate = ([x, y, z], [rx = 0, ry = 0, rz = 0]) => {
  const a = y * cos(rx) - z * sin(rx),
    b = y * sin(rx) + z * cos(rx);
  const c = x * cos(ry) + b * sin(ry),
    d = b * cos(ry) - x * sin(ry);
  return [c * cos(rz) - a * sin(rz), c * sin(rz) + a * cos(rz), d];
};
const add = (p, q) => p.map((v, i) => v + q[i]);
const signed = (c, p) => sign(c) * pow(abs(c), p);
const mats = new Map();
function part(color) {
  if (!mats.has(color)) mats.set(color, { v: [], n: [], indices: [] });
  return mats.get(color);
}
// Superellipsoids give each soft and rigid material its own edge radius.
function shape(c, p, d, r = [], k = 0.28, n = 16) {
  const mesh = part(c),
    base = mesh.v.length / 3;
  for (let j = 0; j <= n / 2; j++) {
    const a = PI * ((2 * j) / n - 0.5);
    for (let i = 0; i < n; i++) {
      const t = (2 * PI * i) / n,
        axis = [cos(a) * cos(t), sin(a), cos(a) * sin(t)];
      const v = axis.map(
        (v, i) => (signed(abs(v) < 1e-7 ? 0 : v, k) * d[i]) / 2,
      );
      const normal = unit(axis.map((v, i) => signed(v, 2 - k) / d[i]));
      mesh.v.push(...add(p, rotate(v, r)));
      mesh.n.push(...rotate(normal, r));
      if (j > 0) {
        const a = base + j * n + i,
          b = base + j * n + ((i + 1) % n);
        if (j > 1) mesh.indices.push(a - n, a, b - n);
        if (j < n / 2) mesh.indices.push(a, b, b - n);
      }
    }
  }
}
const oval = (c, p, d, r) => shape(c, p, d, r, 1, 20);
const box = (c, p, d, r) => shape(c, p, d, r, 0.13, 12);
const cushion = (c, p, d, r) => shape(c, p, d, r, 0.52, 24);
function disk(c, p, r, h) {
  const m = part(c);
  const base = m.v.length / 3;
  for (let i = 0; i < 48; i++) {
    const x = cos((i * PI) / 24),
      z = sin((i * PI) / 24);
    for (let j = 0; j < 4; j++) {
      const edge = j == 0 || j == 3;
      m.v.push(...add(p, [x * r, ((j < 2 ? -1 : 1) * h) / 2, z * r]));
      m.n.push(...(edge ? [0, j < 2 ? -1 : 1, 0] : [x, 0, z]));
    }
    const a = base + 4 * i,
      b = base + 4 * ((i + 1) % 48);
    m.indices.push(a + 1, a + 2, b + 1, b + 1, a + 2, b + 2);
    if (i > 0 && i < 47) m.indices.push(base, a, b, base + 3, b + 3, a + 3);
  }
}
function save(name, angles) {
  const chunks = [],
    views = [],
    accessors = [],
    materials = [],
    primitives = [];
  let offset = 0;
  function append(raw, type, componentType, count, min, max) {
    const buffer = Buffer.from(raw.buffer);
    const view =
      views.push({ buffer: 0, byteOffset: offset, byteLength: buffer.length }) -
      1;
    const padding = (4 - (buffer.length % 4)) % 4;
    chunks.push(buffer, Buffer.alloc(padding));
    offset += buffer.length + padding;
    return (
      accessors.push({
        bufferView: view,
        componentType,
        type,
        count,
        min,
        max,
      }) - 1
    );
  }
  for (const [color, m] of mats) {
    const count = m.v.length / 3;
    if (count >= 65535 || Math.max(...m.indices.slice(-40)) >= count)
      throw Error(name);
    const min = [1e5, 1e5, 1e5],
      max = min.map((x) => -x);
    for (let i = 0; i < m.v.length; i += 3) {
      const v = rotate(m.v.slice(i, i + 3), angles),
        n = rotate(m.n.slice(i, i + 3), angles);
      for (let j = 0; j < 3; j++) {
        const value = Math.fround(v[j] * 0.1);
        min[j] = Math.min(min[j], value);
        max[j] = Math.max(max[j], value);
        m.v[i + j] = value;
        m.n[i + j] = n[j];
      }
    }
    const POSITION = append(
      new Float32Array(m.v),
      "VEC3",
      5126,
      count,
      min,
      max,
    );
    const NORMAL = append(new Float32Array(m.n), "VEC3", 5126, count);
    const indices = append(
      new Uint16Array(m.indices),
      "SCALAR",
      5123,
      m.indices.length,
    );
    const rgb = [16, 8, 0].map((s) => pow(((color >> s) & 255) / 255, 2.2));
    const metal = color === silver || color === gold;
    const material =
      materials.push({
        name: color.toString(16),
        pbrMetallicRoughness: {
          baseColorFactor: [...rgb, 1],
          metallicFactor: metal ? 0.48 : 0.06,
          roughnessFactor: metal ? 0.22 : 0.48,
        },
        emissiveFactor: rgb.map((v) => v * (color === cyan ? 0.42 : 0.09)),
      }) - 1;
    primitives.push({ attributes: { POSITION, NORMAL }, indices, material });
  }
  const json = {
    asset: { version: "2.0", generator: "House Hero" },
    scene: 0,
    scenes: [{ nodes: [0] }],
    nodes: [{ mesh: 0, name }],
    meshes: [{ primitives }],
    materials,
    accessors,
    bufferViews: views,
    buffers: [{ byteLength: offset }],
  };
  let str = JSON.stringify(json);
  while (str.length % 4) str += " ";
  const header = (...a) => Buffer.from(new Uint32Array(a).buffer);
  const glb = Buffer.concat([
    header(0x46546c67, 2, 28 + str.length + offset, str.length, 0x4e4f534a),
    Buffer.from(str),
    header(offset, 0x004e4942),
    ...chunks,
  ]);
  writeFileSync(new URL(name + ".glb", out), glb);
  console.log(name, glb.length, "bytes", primitives.length, "batches");
  mats.clear();
}
const pearl = 0xf7faff,
  steel = 0x243354,
  silver = 0xa0bbda,
  gold = 0xffba48,
  cyan = 0x32eeff,
  blue = 0x2067fa;
const cream = 0xffe8b7,
  orange = 0xff7326,
  walnut = 0x743b2d,
  lilac = 0xbf9cff;
const both = [-1, 1];
function sparkle(p, s) {
  for (const d of [
    [s * 0.21, s, s * 0.22],
    [s * 0.81, s * 0.2, s * 0.22],
  ])
    oval(cream, p, d);
}
export {save, shape, oval, disk, box, cushion, sparkle, pearl, steel, silver, cream, gold, cyan, blue, lilac, orange, walnut, both};

// Two-sided ruled surfaces for curled foliage and ribbon loops.
export function strip(color,rows) {
  const m=part(color);
  function tri(a,b,c) {
    const [x,y,z]=b.map((v,i)=>v-a[i]),[u,v,w]=c.map((s,i)=>s-a[i]);
    const n=unit([y*w-z*v,z*u-x*w,x*v-y*u]);
    if(!n.some(t=>t))return;
    const start=m.v.length/3;
    for(const p of [a,b,c,c,b,a])m.v.push(...p);
    for(let j=0;j<6;j++){m.indices.push(start+j);m.n.push(...n.map(t=>j<3?t:-t));}
  }
  for(let i=1;i<rows.length;i++){
    const [a,b]=rows[i-1],[c,d]=rows[i];
    tri(a,b,c);tri(b,d,c);
  }
}
