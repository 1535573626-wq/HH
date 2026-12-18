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
box(steel, [0, -0.25, 0], [1.85, 0.3, 1.06]);
shape(pearl, [0, -0.07, -0.11], [1.92, 0.38, 0.93], [], 0.28, 28);
shape(steel, [0, -0.11, 0.4], [1.9, 0.48, 0.46], [], 0.25, 24);
shape(blue, [0, -0.1, 0.54], [1.7, 0.345, 0.345]);
for (let i = -6; i <= 6; i++)
  shape(
    i % 2 ? cyan : pearl,
    [i * 0.122, -0.1, 0.546],
    [0.038, 0.36, 0.36],
    [0, 0, 0.21],
    0.4,
    12,
  );
box(silver, [0, 0.063, 0.394], [1.79, 0.045, 0.11]);
box(cyan, [0, 0.086, 0.4], [1.64, 0.024, 0.064]);
for (const x of both) {
  cushion(pearl, [0.924 * x, -0.087, 0.381], [0.15, 0.53, 0.62]);
  oval(steel, [x * 0.929, -0.202, -0.23], [0.146, 0.417, 0.417]);
  oval(silver, [x * 0.995, -0.202, -0.23], [0.05, 0.24, 0.24]);
}
for (const [y, d, r, c] of [
  [0.144, 0.29, 0.57, steel],
  [0.332, 0.22, 0.49, blue],
  [0.502, 0.17, 0.45, silver],
  [0.752, 0.42, 0.35, pearl],
  [0.989, 0.094, 0.354, blue],
])
  shape(c, [0, y, -0.22 - y * 0.36], [r, d, r], [-0.35], 0.37, 24);
for (let j = -2; j <= 2; j++)
  box(steel, [j * 0.08, 0.126, -0.022], [0.032, 0.024, 0.19]);
sparkle([-0.72, 0.6, 0.06], 0.33);
sparkle([-0.39, 0.82, 0.06], 0.15);
save("vacuum", [0.34, -0.5, -0.08]);

function chair(c, pillow) {
  for (const x of both)
    for (const z of both)
      shape(
        walnut,
        [0.56 * x, 0.24, z * 0.49],
        [0.098, 0.47, 0.095],
        [z * 0.14, 0, -x * 0.19],
        0.41,
      );
  cushion(c, [0, 0.617, 0], [1.65, 0.57, 1.48]);
  cushion(c, [0, 1.11, -0.522], [1.67, 1.38, 0.63], [-0.17]);
  cushion(pillow, [0, 0.847, 0.098], [1.185, 0.34, 1.184]);
  for (const x of both) {
    cushion(
      c,
      [x * 0.69, 0.922, 0.043],
      [0.375, 0.847, 1.464],
      [-0.18, 0, -x * 0.12],
    );
    oval(gold, [x * 0.69, 0.874, 0.745], [0.096, 0.096, 0.055]);
  }
  cushion(pillow, [0, 1.29, -0.15], [0.8, 0.79, 0.32], [-0.3, 0.09, -0.16]);
  oval(c, [0.01, 1.29, 0.014], [0.087, 0.087, 0.04]);
}
chair(orange, cream);
save("chair", [0.27, 0.57, -0.03]);

box(0xe9e3ff, [0, 0, 0], [2, 0.152, 1.81]);
box(0x6656bc, [0, 0.78, -0.878], [2, 1.64, 0.116]);
box(0xa786ee, [-0.95, 0.78, 0], [0.116, 1.64, 1.81]);
for (const x of [-0.35, 0.28]) {
  box(cream, [x, 0.98, -0.802], [0.54, 0.88, 0.07]);
  box(0x7be0ff, [x, 0.98, -0.75], [0.455, 0.79, 0.014]);
  box(pearl, [x, 0.985, -0.729], [0.03, 0.8, 0.028]);
  box(pearl, [x, 1.1, -0.729], [0.49, 0.028, 0.028]);
}
disk(0xfaa2bd, [0.02, 0.093, 0.34], 0.469, 0.046);
cushion(lilac, [-0.105, 0.287, -0.291], [1.337, 0.396, 0.675]);
cushion(0x8b64ce, [-0.105, 0.523, -0.56], [1.343, 0.604, 0.274]);
for (const x of both) {
  cushion(0xa07fe5, [-0.105 + x * 0.57, 0.437, -0.266], [0.25, 0.461, 0.69]);
  cushion(
    cream,
    [-0.105 + x * 0.208, 0.558, -0.25],
    [0.351, 0.35, 0.171],
    [-0.31, 0, -x * 0.13],
  );
}
disk(gold, [0.681, 0.629, -0.45], 0.025, 1.104);
shape(cream, [0.681, 1.138, -0.45], [0.37, 0.31, 0.37]);
shape(0xe6f8fc, [-0.59, 0.222, 0.52], [0.24, 0.26, 0.24]);
for (let i = 0; i < 7; i++)
  oval(
    i % 2 ? 0x65df84 : 0x138873,
    [-0.59 + 0.108 * sin(i * 2.4), 0.455, 0.52 + 0.108 * cos(i * 2.4)],
    [0.126, 0.394, 0.09],
    [0.42 * cos(i * 2.4), 0, -0.53 * sin(i * 2.4)],
  );
save("loft", [0.33, -0.64, 0]);

for (const [i, c] of [
  0x3ff6ca, 0x45aaff, 0xffca4f, 0xff681c, 0xafdeff,
].entries()) {
  cushion(steel, [0, 0, 0], [0.998, 1.12, 0.481]);
  box(c, [0, -0.58, 0], [1.07, 0.34, 0.604]);
  box(silver, [0, -0.749, 0], [1.033, 0.067, 0.545]);
  box(steel, [0, -0.57, 0.302], [0.538, 0.164, 0.046]);
  box(cyan, [0, -0.57, 0.336], [0.36, 0.06, 0.026]);
  for (let j = 0; j < 4; j++) {
    const h = [0.782, 0.942, 0.863, 0.675][j],
      x = (j - 1.5) * 0.257;
    cushion(steel, [x, 0.371 + h / 2, 0], [0.237, h, 0.394]);
    for (let k = 0; k < 3; k++)
      cushion(
        k == 2 ? pearl : c,
        [x, 0.465 + (h - 0.2) * k * 0.496, 0.148],
        [0.215, h * 0.281, 0.186],
      );
  }
  cushion(c, [-0.581, 0.104, 0], [0.293, 0.782, 0.41], [0, 0, 0.53]);
  cushion(c, [0, 0.037, 0.21], [0.888, 0.736, 0.201]);
  oval(steel, [0, 0, 0.304], [0.502, 0.502, 0.115]);
  if (i === 3) {
    oval(gold, [0, 0, 0.371], [0.389, 0.31, 0.091]);
    for (const j of both)
      oval(steel, [j * 0.079, 0.034, 0.415], [0.075, 0.09, 0.03]);
  } else {
    for (let a = 0; a < (i === 4 ? 3 : 2); a++)
      oval(
        i === 2 ? cream : pearl,
        [0, 0, 0.371],
        [0.087, 0.396, 0.082],
        [0, 0, (a * PI) / (i === 4 ? 3 : 2)],
      );
  }
  save("glove" + i, [0.099, -0.312, -0.17]);
}

// Small, low-poly surface accents. Keep the origins on the contact plane.
for (let i = 0; i < 4; i++) {
  for (let j = 0; j < 4 + i; j++) {
    const t = 2.4 * j + 0.83 * i,
      r = j ? 0.21 + j * 0.088 : 0,
      s = j ? 0.18 + (j % 3) * 0.055 : 0.56;
    shape(
      j % 2 ? 0xc8b59d : 0xaa9076,
      [r * cos(t), 0.07 * s, r * sin(t)],
      [s * 1.45, s * 0.34, s],
      [0, t],
      0.91,
      8,
    );
  }
  save("dust" + i, []);
  for (let j = 0; j < 3 + i; j++) {
    const t = 2.4 * j + 0.83 * i,
      r = j ? 0.27 + j * 0.082 : 0,
      s = j ? 0.13 + (j % 3) * 0.04 : 0.61;
    const x = r * cos(t),
      z = r * sin(t);
    shape(0x5ba9c6, [x, 0.018 * s, z], [s * 1.18, s * 0.28, s], [0, t], 1, 10);
    shape(
      0xecffff,
      [x - 0.19 * s, s * 0.137, z - 0.09 * s],
      [s * 0.23, s * 0.035, s * 0.11],
      [],
      1,
      6,
    );
  }
  save("water" + i, []);
  for (let j = 0; j < 4 + i; j++) {
    const t = 2.4 * j + 0.83 * i,
      r = j ? 0.16 + j * 0.068 : 0,
      s = j ? 0.2 + (j % 3) * 0.072 : 0.64;
    const x = r * cos(t),
      z = r * sin(t);
    shape(
      0xff880d,
      [x, 0.02 * s, z],
      [s * 1.4, s * 0.14, s * 1.2],
      [0, t],
      0.59,
      8,
    );
    shape(
      j % 2 ? 0x402337 : 0x622025,
      [x, 0.075 * s, z],
      [s * 1.24, s * 0.26, s * 0.98],
      [0.05, t],
      0.52,
      8,
    );
  }
  save("lava" + i, []);
}
