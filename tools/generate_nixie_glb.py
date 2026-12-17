"""
Generates real 3D PBR glTF 2.0 (.glb) assets for the C10ck IN-14 Nixie tube rack:
  - app/src/main/assets/models/nixie_in14.glb
  - app/src/main/assets/models/nixie_chassis.glb
"""

from __future__ import annotations

import json
import math
import struct
from pathlib import Path
from typing import Iterable


def vec_sub(a: tuple[float, float, float], b: tuple[float, float, float]) -> tuple[float, float, float]:
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def vec_add(a: tuple[float, float, float], b: tuple[float, float, float]) -> tuple[float, float, float]:
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])


def vec_scale(a: tuple[float, float, float], s: float) -> tuple[float, float, float]:
    return (a[0] * s, a[1] * s, a[2] * s)


def vec_dot(a: tuple[float, float, float], b: tuple[float, float, float]) -> float:
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def vec_cross(a: tuple[float, float, float], b: tuple[float, float, float]) -> tuple[float, float, float]:
    return (
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )


def vec_norm(a: tuple[float, float, float]) -> tuple[float, float, float]:
    length = math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])
    if length < 1e-8:
        return (0.0, 1.0, 0.0)
    return (a[0] / length, a[1] / length, a[2] / length)


class MeshBuilder:
    def __init__(self) -> None:
        self.positions: list[tuple[float, float, float]] = []
        self.normals: list[tuple[float, float, float]] = []
        self.indices: list[int] = []

    def add_vertex(self, pos: tuple[float, float, float], nrm: tuple[float, float, float]) -> int:
        idx = len(self.positions)
        self.positions.append(pos)
        self.normals.append(vec_norm(nrm))
        return idx

    def add_tri(self, a: int, b: int, c: int) -> None:
        self.indices.extend((a, b, c))

    def add_quad(self, a: int, b: int, c: int, d: int) -> None:
        self.indices.extend((a, b, c, a, c, d))

    def add_sphere(self, center: tuple[float, float, float], radius: float, rings: int = 8, sectors: int = 12) -> None:
        base = len(self.positions)
        for r in range(rings + 1):
            phi = math.pi * r / rings
            sin_p = math.sin(phi)
            cos_p = math.cos(phi)
            for s in range(sectors + 1):
                theta = 2.0 * math.pi * s / sectors
                nx = sin_p * math.cos(theta)
                ny = cos_p
                nz = sin_p * math.sin(theta)
                px = center[0] + radius * nx
                py = center[1] + radius * ny
                pz = center[2] + radius * nz
                self.add_vertex((px, py, pz), (nx, ny, nz))

        stride = sectors + 1
        for r in range(rings):
            for s in range(sectors):
                i0 = base + r * stride + s
                i1 = i0 + stride
                i2 = i1 + 1
                i3 = i0 + 1
                self.add_quad(i0, i3, i2, i1)

    def add_polyline_tube(
        self,
        points: list[tuple[float, float, float]],
        radius: float,
        sides: int = 6,
        cap_ends: bool = True,
    ) -> None:
        if len(points) < 2:
            return

        cleaned: list[tuple[float, float, float]] = [points[0]]
        for p in points[1:]:
            if math.dist(cleaned[-1], p) > 1e-6:
                cleaned.append(p)
        if len(cleaned) < 2:
            return

        # Split at sharp corners (angle > ~44 deg) so miter rings never pinch straight bars
        sub_polylines: list[list[tuple[float, float, float]]] = []
        current: list[tuple[float, float, float]] = [cleaned[0]]
        for i in range(1, len(cleaned) - 1):
            t_in = vec_norm(vec_sub(cleaned[i], cleaned[i - 1]))
            t_out = vec_norm(vec_sub(cleaned[i + 1], cleaned[i]))
            current.append(cleaned[i])
            if vec_dot(t_in, t_out) < 0.72:
                sub_polylines.append(current)
                current = [cleaned[i]]
        current.append(cleaned[-1])
        sub_polylines.append(current)

        joint_points: list[tuple[float, float, float]] = []

        def add_joint_if_new(pt: tuple[float, float, float]) -> None:
            for existing in joint_points:
                if math.dist(existing, pt) < 1e-5:
                    return
            joint_points.append(pt)

        for seg in sub_polylines:
            if len(seg) < 2:
                continue

            tangents: list[tuple[float, float, float]] = []
            for i, p in enumerate(seg):
                if i == 0:
                    t = vec_norm(vec_sub(seg[1], p))
                elif i == len(seg) - 1:
                    t = vec_norm(vec_sub(p, seg[-2]))
                else:
                    t1 = vec_norm(vec_sub(p, seg[i - 1]))
                    t2 = vec_norm(vec_sub(seg[i + 1], p))
                    t = vec_norm(vec_add(t1, t2))
                    if math.sqrt(vec_dot(t, t)) < 1e-5:
                        t = t1
                tangents.append(t)

            # Initial orthonormal frame
            t0 = tangents[0]
            ref = (0.0, 0.0, 1.0) if abs(t0[2]) < 0.85 else (1.0, 0.0, 0.0)
            u = vec_norm(vec_cross(ref, t0))
            v = vec_norm(vec_cross(t0, u))

            ring_indices: list[list[int]] = []
            for i, p in enumerate(seg):
                ti = tangents[i]
                if i > 0:
                    # Parallel transport frame to avoid twist
                    u_proj = vec_sub(u, vec_scale(ti, vec_dot(u, ti)))
                    if math.sqrt(vec_dot(u_proj, u_proj)) < 1e-5:
                        ref_i = (0.0, 0.0, 1.0) if abs(ti[2]) < 0.85 else (1.0, 0.0, 0.0)
                        u = vec_norm(vec_cross(ref_i, ti))
                    else:
                        u = vec_norm(u_proj)
                    v = vec_norm(vec_cross(ti, u))

                ring: list[int] = []
                for s in range(sides):
                    ang = 2.0 * math.pi * s / sides
                    ca = math.cos(ang)
                    sa = math.sin(ang)
                    nrm = vec_add(vec_scale(u, ca), vec_scale(v, sa))
                    pos = vec_add(p, vec_scale(nrm, radius))
                    ring.append(self.add_vertex(pos, nrm))
                ring_indices.append(ring)

            for i in range(len(ring_indices) - 1):
                r0 = ring_indices[i]
                r1 = ring_indices[i + 1]
                for s in range(sides):
                    sn = (s + 1) % sides
                    self.add_quad(r0[s], r0[sn], r1[sn], r1[s])

            if cap_ends:
                add_joint_if_new(seg[0])
                add_joint_if_new(seg[-1])

        if cap_ends:
            for jpt in joint_points:
                self.add_sphere(jpt, radius * 1.01, rings=4, sectors=sides)

    def add_cylinder(
        self,
        y_bottom: float,
        y_top: float,
        radius_bottom: float,
        radius_top: float | None = None,
        x_center: float = 0.0,
        z_center: float = 0.0,
        segments: int = 24,
        cap_top: bool = True,
        cap_bottom: bool = True,
    ) -> None:
        r_top = radius_bottom if radius_top is None else radius_top
        dy = y_top - y_bottom
        dr = radius_bottom - r_top
        slope_len = math.hypot(dy, dr) or 1.0
        ny_slope = dr / slope_len
        nr_slope = dy / slope_len

        base = len(self.positions)
        for s in range(segments + 1):
            ang = 2.0 * math.pi * s / segments
            ca = math.cos(ang)
            sa = math.sin(ang)
            nrm = (ca * nr_slope, ny_slope, sa * nr_slope)
            self.add_vertex((x_center + radius_bottom * ca, y_bottom, z_center + radius_bottom * sa), nrm)
            self.add_vertex((x_center + r_top * ca, y_top, z_center + r_top * sa), nrm)

        for s in range(segments):
            b0 = base + s * 2
            t0 = b0 + 1
            b1 = b0 + 2
            t1 = b0 + 3
            self.add_quad(b0, t0, t1, b1)

        if cap_top and r_top > 1e-6:
            tc = self.add_vertex((x_center, y_top, z_center), (0.0, 1.0, 0.0))
            ring_base = len(self.positions)
            for s in range(segments + 1):
                ang = 2.0 * math.pi * s / segments
                self.add_vertex((x_center + r_top * math.cos(ang), y_top, z_center + r_top * math.sin(ang)), (0.0, 1.0, 0.0))
            for s in range(segments):
                self.add_tri(tc, ring_base + s + 1, ring_base + s)

        if cap_bottom and radius_bottom > 1e-6:
            bc = self.add_vertex((x_center, y_bottom, z_center), (0.0, -1.0, 0.0))
            ring_base = len(self.positions)
            for s in range(segments + 1):
                ang = 2.0 * math.pi * s / segments
                self.add_vertex((x_center + radius_bottom * math.cos(ang), y_bottom, z_center + radius_bottom * math.sin(ang)), (0.0, -1.0, 0.0))
            for s in range(segments):
                self.add_tri(bc, ring_base + s, ring_base + s + 1)

    def add_lathe_profile(self, profile: list[tuple[float, float]], segments: int = 28) -> None:
        """Profile is list of (radius, y) from bottom to top."""
        ring_verts: list[list[int]] = []
        for idx, (r, y) in enumerate(profile):
            if idx == 0:
                dr = profile[1][0] - r
                dy = profile[1][1] - y
            elif idx == len(profile) - 1:
                dr = r - profile[-2][0]
                dy = y - profile[-2][1]
            else:
                dr = profile[idx + 1][0] - profile[idx - 1][0]
                dy = profile[idx + 1][1] - profile[idx - 1][1]

            seg_len = math.hypot(dr, dy) or 1.0
            # Outward normal for bottom-to-top profile: (dy, -dr)
            nr = dy / seg_len
            ny = -dr / seg_len

            ring: list[int] = []
            for s in range(segments + 1):
                ang = 2.0 * math.pi * s / segments
                ca = math.cos(ang)
                sa = math.sin(ang)
                pos = (r * ca, y, r * sa)
                nrm = (nr * ca, ny, nr * sa)
                ring.append(self.add_vertex(pos, nrm))
            ring_verts.append(ring)

        for row in range(len(ring_verts) - 1):
            r0 = ring_verts[row]
            r1 = ring_verts[row + 1]
            for s in range(segments):
                self.add_quad(r0[s], r1[s], r1[s + 1], r0[s + 1])

    def add_box(self, x0: float, x1: float, y0: float, y1: float, z0: float, z1: float) -> None:
        faces = [
            # +Z front
            ((x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1), (0.0, 0.0, 1.0)),
            # -Z back
            ((x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0), (0.0, 0.0, -1.0)),
            # +X right
            ((x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (1.0, 0.0, 0.0)),
            # -X left
            ((x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0), (-1.0, 0.0, 0.0)),
            # +Y top
            ((x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0), (0.0, 1.0, 0.0)),
            # -Y bottom
            ((x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1), (0.0, -1.0, 0.0)),
        ]
        for p0, p1, p2, p3, nrm in faces:
            i0 = self.add_vertex(p0, nrm)
            i1 = self.add_vertex(p1, nrm)
            i2 = self.add_vertex(p2, nrm)
            i3 = self.add_vertex(p3, nrm)
            self.add_quad(i0, i1, i2, i3)


def sample_oval(
    left: float,
    top: float,
    right: float,
    bottom: float,
    start_deg: float,
    sweep_deg: float,
    steps: int = 24,
) -> list[tuple[float, float]]:
    cx = (left + right) * 0.5
    cy = (top + bottom) * 0.5
    rx = (right - left) * 0.5
    ry = (bottom - top) * 0.5
    pts: list[tuple[float, float]] = []
    for i in range(steps + 1):
        ang = math.radians(start_deg + sweep_deg * (i / steps))
        pts.append((cx + rx * math.cos(ang), cy + ry * math.sin(ang)))
    return pts


def digit_strokes_normalized(digit: str) -> list[list[tuple[float, float]]]:
    """Normalized [0..1, 0..1] (x right, y down) strokes matching IN-14 reference photos."""
    if digit == "0":
        return [sample_oval(0.12, 0.04, 0.88, 0.96, 0.0, 360.0, steps=22)]
    if digit == "1":
        return [[(0.28, 0.19), (0.52, 0.04), (0.52, 0.96)]]
    if digit == "2":
        arch = sample_oval(0.14, 0.04, 0.86, 0.52, 185.0, 200.0, steps=18)
        arch.extend([(0.12, 0.96), (0.88, 0.96)])
        return [arch]
    if digit == "3":
        loop = sample_oval(0.12, 0.45, 0.88, 0.96, 265.0, 275.0, steps=20)
        return [[(0.16, 0.05), (0.84, 0.05), (0.46, 0.45)] + loop]
    if digit == "4":
        return [[(0.66, 0.96), (0.66, 0.04), (0.10, 0.72), (0.90, 0.72)]]
    if digit == "5":
        bowl = sample_oval(0.12, 0.46, 0.88, 0.96, 220.0, 320.0, steps=20)
        return [[(0.85, 0.05), (0.28, 0.05), (0.19, 0.53)] + bowl]
    if digit == "6":
        return [
            sample_oval(0.12, 0.48, 0.88, 0.96, 0.0, 360.0, steps=20),
            [(0.65, 0.04), (0.15, 0.64)],
        ]
    if digit == "7":
        return [[(0.12, 0.05), (0.88, 0.05), (0.34, 0.96)]]
    if digit == "8":
        return [
            sample_oval(0.18, 0.04, 0.82, 0.48, 0.0, 360.0, steps=16),
            sample_oval(0.12, 0.48, 0.88, 0.96, 0.0, 360.0, steps=20),
        ]
    if digit == "9":
        return [
            sample_oval(0.12, 0.04, 0.88, 0.52, 0.0, 360.0, steps=20),
            [(0.85, 0.36), (0.35, 0.96)],
        ]
    raise ValueError(f"Unsupported digit: {digit}")


def map_digit_point(nx: float, ny: float, z: float) -> tuple[float, float, float]:
    # Tube inner digit box: x in [-0.058, +0.058], y in [-0.150, +0.145]
    x = -0.058 + nx * 0.116
    y = 0.145 - ny * 0.295
    return (x, y, z)


def build_glb(
    nodes_spec: list[dict],
    materials: list[dict],
    extensions_used: list[str] | None = None,
) -> bytes:
    """Packs mesh specs into a spec-compliant glTF 2.0 binary (.glb) file."""
    bin_chunks = bytearray()
    buffer_views: list[dict] = []
    accessors: list[dict] = []
    meshes: list[dict] = []
    nodes: list[dict] = []

    def append_bytes(data: bytes) -> tuple[int, int]:
        while len(bin_chunks) % 4 != 0:
            bin_chunks.append(0)
        offset = len(bin_chunks)
        bin_chunks.extend(data)
        return offset, len(data)

    for node_idx, spec in enumerate(nodes_spec):
        mb: MeshBuilder = spec["mesh"]
        mat_idx: int = spec["material"]
        name: str = spec["name"]

        pos_bytes = bytearray()
        min_v = [float("inf"), float("inf"), float("inf")]
        max_v = [float("-inf"), float("-inf"), float("-inf")]
        for x, y, z in mb.positions:
            pos_bytes.extend(struct.pack("<3f", x, y, z))
            if x < min_v[0]:
                min_v[0] = x
            if y < min_v[1]:
                min_v[1] = y
            if z < min_v[2]:
                min_v[2] = z
            if x > max_v[0]:
                max_v[0] = x
            if y > max_v[1]:
                max_v[1] = y
            if z > max_v[2]:
                max_v[2] = z

        nrm_bytes = bytearray()
        for nx, ny, nz in mb.normals:
            nrm_bytes.extend(struct.pack("<3f", nx, ny, nz))

        idx_bytes = bytearray()
        use_u32 = len(mb.positions) > 65535
        if use_u32:
            for i in mb.indices:
                idx_bytes.extend(struct.pack("<I", i))
            idx_component_type = 5125
        else:
            for i in mb.indices:
                idx_bytes.extend(struct.pack("<H", i))
            idx_component_type = 5123

        pos_off, pos_len = append_bytes(bytes(pos_bytes))
        nrm_off, nrm_len = append_bytes(bytes(nrm_bytes))
        idx_off, idx_len = append_bytes(bytes(idx_bytes))

        bv_pos = len(buffer_views)
        buffer_views.append({"buffer": 0, "byteOffset": pos_off, "byteLength": pos_len, "target": 34962})
        bv_nrm = len(buffer_views)
        buffer_views.append({"buffer": 0, "byteOffset": nrm_off, "byteLength": nrm_len, "target": 34962})
        bv_idx = len(buffer_views)
        buffer_views.append({"buffer": 0, "byteOffset": idx_off, "byteLength": idx_len, "target": 34963})

        acc_pos = len(accessors)
        accessors.append(
            {
                "bufferView": bv_pos,
                "componentType": 5126,
                "count": len(mb.positions),
                "type": "VEC3",
                "min": min_v,
                "max": max_v,
            }
        )
        acc_nrm = len(accessors)
        accessors.append(
            {
                "bufferView": bv_nrm,
                "componentType": 5126,
                "count": len(mb.normals),
                "type": "VEC3",
            }
        )
        acc_idx = len(accessors)
        accessors.append(
            {
                "bufferView": bv_idx,
                "componentType": idx_component_type,
                "count": len(mb.indices),
                "type": "SCALAR",
            }
        )

        mesh_idx = len(meshes)
        meshes.append(
            {
                "name": name,
                "primitives": [
                    {
                        "attributes": {"POSITION": acc_pos, "NORMAL": acc_nrm},
                        "indices": acc_idx,
                        "material": mat_idx,
                    }
                ],
            }
        )
        nodes.append({"name": name, "mesh": mesh_idx})

    while len(bin_chunks) % 4 != 0:
        bin_chunks.append(0)

    gltf_dict: dict = {
        "asset": {"version": "2.0", "generator": "C10ck-Nixie3D-Generator"},
        "scene": 0,
        "scenes": [{"nodes": list(range(len(nodes)))}],
        "nodes": nodes,
        "meshes": meshes,
        "materials": materials,
        "accessors": accessors,
        "bufferViews": buffer_views,
        "buffers": [{"byteLength": len(bin_chunks)}],
    }
    if extensions_used:
        gltf_dict["extensionsUsed"] = extensions_used

    json_bytes = json.dumps(gltf_dict, separators=(",", ":")).encode("utf-8")
    while len(json_bytes) % 4 != 0:
        json_bytes += b" "

    total_len = 12 + 8 + len(json_bytes) + 8 + len(bin_chunks)
    out = bytearray()
    out.extend(struct.pack("<III", 0x46546C67, 2, total_len))
    out.extend(struct.pack("<II", len(json_bytes), 0x4E4F534A))
    out.extend(json_bytes)
    out.extend(struct.pack("<II", len(bin_chunks), 0x004E4942))
    out.extend(bin_chunks)
    return bytes(out)


def generate_nixie_tube_glb(dest: Path) -> None:
    materials = [
        # 0: mat_cathode_off (dark low-glare gunmetal so unlit wires never wash out lit digits)
        {
            "name": "mat_cathode_off",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.10, 0.085, 0.075, 1.0],
                "metallicFactor": 0.72,
                "roughnessFactor": 0.50,
            },
        },
        # 1: mat_cathode_lit (HDR emissive neon orange-gold calibrated for 0.0052 plasma sheath)
        {
            "name": "mat_cathode_lit",
            "pbrMetallicRoughness": {
                "baseColorFactor": [1.0, 0.62, 0.18, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.16,
            },
            "emissiveFactor": [1.0, 0.35, 0.02],
            "extensions": {"KHR_materials_emissive_strength": {"emissiveStrength": 16.0}},
        },
        # 2: mat_dot_dim (dimmed pulsing separator dot)
        {
            "name": "mat_dot_dim",
            "pbrMetallicRoughness": {
                "baseColorFactor": [1.0, 0.52, 0.18, 1.0],
                "metallicFactor": 0.0,
                "roughnessFactor": 0.22,
            },
            "emissiveFactor": [1.0, 0.32, 0.02],
            "extensions": {"KHR_materials_emissive_strength": {"emissiveStrength": 3.6}},
        },
        # 3: mat_anode_mesh
        {
            "name": "mat_anode_mesh",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.09, 0.07, 0.06, 1.0],
                "metallicFactor": 0.82,
                "roughnessFactor": 0.42,
            },
        },
        # 4: mat_ceramic_base
        {
            "name": "mat_ceramic_base",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.055, 0.045, 0.040, 1.0],
                "metallicFactor": 0.22,
                "roughnessFactor": 0.74,
            },
        },
        # 5: mat_metal_pin
        {
            "name": "mat_metal_pin",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.50, 0.41, 0.34, 1.0],
                "metallicFactor": 0.92,
                "roughnessFactor": 0.28,
            },
        },
        # 6: mat_glass
        {
            "name": "mat_glass",
            "alphaMode": "BLEND",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.18, 0.11, 0.07, 0.11],
                "metallicFactor": 0.04,
                "roughnessFactor": 0.05,
            },
        },
    ]

    nodes_spec: list[dict] = []

    # Authentic IN-14 back-to-front Z stacking order (front-to-back: 6 -> 7 -> 5 -> 8 -> 4 -> 3 -> 9 -> 2 -> 0 -> 1)
    cathode_order = ["1", "0", "2", "9", "3", "4", "8", "5", "7", "6"]

    # Merged static unlit wire stack (hairline metallic digits + ceramic leads + dot stem -> 1 draw call per tube)
    unlit_stack_mb = MeshBuilder()
    for idx, digit in enumerate(cathode_order):
        z_depth = -0.040 + (idx / 9.0) * 0.080
        for stroke in digit_strokes_normalized(digit):
            pts_3d = [map_digit_point(nx, ny, z_depth) for nx, ny in stroke]
            unlit_stack_mb.add_polyline_tube(pts_3d, radius=0.00105, sides=3, cap_ends=False)
        lead_x = -0.045 + (idx / 9.0) * 0.090
        unlit_stack_mb.add_polyline_tube(
            [(lead_x, -0.150, z_depth), (lead_x, -0.185, z_depth)],
            radius=0.0010,
            sides=3,
            cap_ends=False,
        )
    # Decimal dot lead stem
    unlit_stack_mb.add_polyline_tube(
        [(0.0, -0.145, 0.048), (0.0, -0.185, 0.048)],
        radius=0.0010,
        sides=3,
        cap_ends=False,
    )
    nodes_spec.append({"name": "cathode_stack_unlit", "mesh": unlit_stack_mb, "material": 0})

    # 10 active neon plasma glow meshes (glow_0..glow_9), switched via visibility layer mask
    for idx, digit in enumerate(cathode_order):
        z_depth = -0.040 + (idx / 9.0) * 0.080
        glow_mb = MeshBuilder()
        for stroke in digit_strokes_normalized(digit):
            pts_3d = [map_digit_point(nx, ny, z_depth) for nx, ny in stroke]
            glow_mb.add_polyline_tube(pts_3d, radius=0.0052, sides=6, cap_ends=True)
        nodes_spec.append({"name": f"glow_{digit}", "mesh": glow_mb, "material": 1})

    # Internal decimal dot cathode sphere (swaps material between mat_cathode_off / lit / dim)
    dot_mb = MeshBuilder()
    dot_mb.add_sphere((0.0, -0.145, 0.048), radius=0.0085, rings=6, sectors=10)
    nodes_spec.append({"name": "dot_center", "mesh": dot_mb, "material": 0})

    # Hidden tiny primitives tucked inside opaque ceramic base so gltfio retains lit/dim materials
    holder_lit = MeshBuilder()
    holder_lit.add_sphere((0.0, -0.220, 0.0), radius=0.002, rings=4, sectors=6)
    nodes_spec.append({"name": "mat_holder_lit", "mesh": holder_lit, "material": 1})

    holder_dim = MeshBuilder()
    holder_dim.add_sphere((0.004, -0.220, 0.0), radius=0.002, rings=4, sectors=6)
    nodes_spec.append({"name": "mat_holder_dim", "mesh": holder_dim, "material": 2})

    # Anode cage: vertical side rods, horizontal support bars, and fine orthogonal front/back grid
    anode_mb = MeshBuilder()
    anode_mb.add_polyline_tube([(-0.071, -0.182, 0.0), (-0.071, 0.176, 0.0)], radius=0.0030, sides=6, cap_ends=False)
    anode_mb.add_polyline_tube([(0.071, -0.182, 0.0), (0.071, 0.176, 0.0)], radius=0.0030, sides=6, cap_ends=False)
    # Iconic internal horizontal/vertical wire crossbars visible in real IN-14 photos
    anode_mb.add_polyline_tube([(-0.071, 0.078, -0.045), (0.071, 0.078, -0.045)], radius=0.0016, sides=5, cap_ends=False)
    anode_mb.add_polyline_tube([(-0.071, -0.084, -0.045), (0.071, -0.084, -0.045)], radius=0.0016, sides=5, cap_ends=False)
    anode_mb.add_polyline_tube([(0.0, -0.176, -0.045), (0.0, 0.168, -0.045)], radius=0.0015, sides=5, cap_ends=False)

    # Fine front orthogonal anode mesh wires
    mesh_z = 0.058
    vx = -0.060
    while vx <= 0.0601:
        anode_mb.add_polyline_tube([(vx, -0.164, mesh_z), (vx, 0.164, mesh_z)], radius=0.00052, sides=3, cap_ends=False)
        vx += 0.024
    hy = -0.140
    while hy <= 0.1401:
        anode_mb.add_polyline_tube([(-0.066, hy, mesh_z), (0.066, hy, mesh_z)], radius=0.00052, sides=3, cap_ends=False)
        hy += 0.028

    nodes_spec.append({"name": "anode_cage", "mesh": anode_mb, "material": 3})

    # Ceramic socket base & internal wafer plates
    ceramic_mb = MeshBuilder()
    ceramic_mb.add_cylinder(-0.256, -0.192, 0.095, 0.095, segments=16)
    ceramic_mb.add_cylinder(-0.192, -0.176, 0.074, 0.074, segments=16)
    ceramic_mb.add_cylinder(0.168, 0.178, 0.073, 0.073, segments=16)
    nodes_spec.append({"name": "ceramic_base", "mesh": ceramic_mb, "material": 4})

    # Socket pins protruding below ceramic base (lean 9 visible front/side pins)
    pins_mb = MeshBuilder()
    pin_count = 9
    for i in range(pin_count):
        ang = 2.0 * math.pi * i / pin_count
        px = 0.062 * math.cos(ang)
        pz = 0.062 * math.sin(ang)
        pins_mb.add_cylinder(-0.296, -0.252, 0.0044, 0.0044, x_center=px, z_center=pz, segments=6)
    nodes_spec.append({"name": "metal_pins", "mesh": pins_mb, "material": 5})

    # Translucent outer IN-14 glass envelope with curved dome and top exhaust tip nipple
    glass_mb = MeshBuilder()
    glass_profile: list[tuple[float, float]] = [
        (0.088, -0.200),
        (0.092, -0.190),
        (0.092, 0.178),
    ]
    dome_steps = 5
    for i in range(1, dome_steps + 1):
        theta = (math.pi * 0.42) * (i / dome_steps)
        r = 0.092 * math.cos(theta)
        y = 0.178 + 0.062 * math.sin(theta)
        glass_profile.append((r, y))
    # Exhaust tip nipple
    glass_profile.extend(
        [
            (0.017, 0.246),
            (0.013, 0.264),
            (0.007, 0.278),
            (0.0005, 0.283),
        ]
    )
    glass_mb.add_lathe_profile(glass_profile, segments=20)
    nodes_spec.append({"name": "glass_envelope", "mesh": glass_mb, "material": 6})

    glb_bytes = build_glb(
        nodes_spec=nodes_spec,
        materials=materials,
        extensions_used=["KHR_materials_emissive_strength"],
    )
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_bytes(glb_bytes)


def generate_chassis_glb(dest: Path) -> None:
    materials = [
        # 0: brushed gunmetal chassis
        {
            "name": "mat_chassis_metal",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.11, 0.09, 0.08, 1.0],
                "metallicFactor": 0.85,
                "roughnessFactor": 0.36,
            },
        },
        # 1: dark recessed socket ring
        {
            "name": "mat_socket_collar",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.045, 0.038, 0.035, 1.0],
                "metallicFactor": 0.55,
                "roughnessFactor": 0.50,
            },
        },
        # 2: steel bolts
        {
            "name": "mat_bolt_steel",
            "pbrMetallicRoughness": {
                "baseColorFactor": [0.45, 0.39, 0.34, 1.0],
                "metallicFactor": 0.92,
                "roughnessFactor": 0.26,
            },
        },
    ]

    bar_mb = MeshBuilder()
    bar_mb.add_box(-0.94, 0.94, -0.350, -0.256, -0.145, 0.145)

    collars_mb = MeshBuilder()
    for i in range(8):
        tx = -0.7525 + i * 0.215
        collars_mb.add_cylinder(-0.258, -0.246, 0.101, 0.097, x_center=tx, z_center=0.0, segments=24)

    bolts_mb = MeshBuilder()
    for bx in (-0.89, 0.89):
        for bz in (-0.11, 0.11):
            bolts_mb.add_cylinder(-0.256, -0.243, 0.015, 0.014, x_center=bx, z_center=bz, segments=12)

    nodes_spec = [
        {"name": "chassis_bar", "mesh": bar_mb, "material": 0},
        {"name": "socket_collars", "mesh": collars_mb, "material": 1},
        {"name": "corner_bolts", "mesh": bolts_mb, "material": 2},
    ]

    glb_bytes = build_glb(nodes_spec=nodes_spec, materials=materials)
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_bytes(glb_bytes)


def main() -> None:
    root = Path(__file__).resolve().parent.parent
    models_dir = root / "app" / "src" / "main" / "assets" / "models"
    tube_path = models_dir / "nixie_in14.glb"
    chassis_path = models_dir / "nixie_chassis.glb"

    generate_nixie_tube_glb(tube_path)
    generate_chassis_glb(chassis_path)
    print(f"Generated {tube_path} ({tube_path.stat().st_size} bytes)")
    print(f"Generated {chassis_path} ({chassis_path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
