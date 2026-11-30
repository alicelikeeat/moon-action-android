// FBX → GLB conversion (binary and ASCII FBX) through the vendored ufbx library, so imported FBX characters load through
// the same gltfio path as .glb files: node hierarchy (TRS), triangulated meshes split per material, skinning (up to 4
// weights per vertex), base-colour materials with embedded or side-by-side textures. Converted to right-handed Y-up
// metres like the iOS FBXLoader.
#include "fbx2glb.h"
#include "ufbx/ufbx.h"

#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

// ---------------------------------------------------------------- growable byte / text buffers

typedef struct { uint8_t *data; size_t len, cap; } Buf;

static void buf_reserve(Buf *b, size_t extra) {
    if (b->len + extra <= b->cap) return;
    size_t cap = b->cap ? b->cap : 4096;
    while (cap < b->len + extra) cap *= 2;
    b->data = (uint8_t *)realloc(b->data, cap);
    b->cap = cap;
}

static void buf_put(Buf *b, const void *p, size_t n) {
    buf_reserve(b, n);
    memcpy(b->data + b->len, p, n);
    b->len += n;
}

static void buf_align(Buf *b, size_t a, uint8_t pad) {
    while (b->len % a) buf_put(b, &pad, 1);
}

static void txt(Buf *b, const char *fmt, ...) __attribute__((format(printf, 2, 3)));
#include <stdarg.h>
static void txt(Buf *b, const char *fmt, ...) {
    char tmp[1024];
    va_list ap;
    va_start(ap, fmt);
    int n = vsnprintf(tmp, sizeof(tmp), fmt, ap);
    va_end(ap);
    if (n < 0) return;
    if ((size_t)n < sizeof(tmp)) { buf_put(b, tmp, (size_t)n); return; }
    char *big = (char *)malloc((size_t)n + 1);
    va_start(ap, fmt);
    vsnprintf(big, (size_t)n + 1, fmt, ap);
    va_end(ap);
    buf_put(b, big, (size_t)n);
    free(big);
}

static void json_str(Buf *b, const char *s, size_t n) {
    buf_put(b, "\"", 1);
    for (size_t i = 0; i < n; i++) {
        unsigned char c = (unsigned char)s[i];
        if (c == '"' || c == '\\') { buf_put(b, "\\", 1); buf_put(b, &c, 1); }
        else if (c < 0x20) txt(b, "\\u%04x", c);
        else buf_put(b, &c, 1);
    }
    buf_put(b, "\"", 1);
}

// ---------------------------------------------------------------- glTF accumulation

typedef struct {
    Buf json_accessors, json_views, json_meshes, json_nodes, json_skins, json_materials, json_images, json_textures;
    Buf bin;
    int n_accessors, n_views, n_meshes, n_nodes, n_skins, n_materials, n_images, n_textures;
} Gltf;

static int add_view(Gltf *g, const void *data, size_t bytes, int target) {
    buf_align(&g->bin, 4, 0);
    size_t off = g->bin.len;
    buf_put(&g->bin, data, bytes);
    if (g->n_views) buf_put(&g->json_views, ",", 1);
    if (target) txt(&g->json_views, "{\"buffer\":0,\"byteOffset\":%zu,\"byteLength\":%zu,\"target\":%d}", off, bytes, target);
    else txt(&g->json_views, "{\"buffer\":0,\"byteOffset\":%zu,\"byteLength\":%zu}", off, bytes);
    return g->n_views++;
}

// componentType: 5126 float, 5123 ushort, 5125 uint
static int add_accessor(Gltf *g, int view, int componentType, size_t count, const char *type, const float *mn, const float *mx, int comps) {
    if (g->n_accessors) buf_put(&g->json_accessors, ",", 1);
    txt(&g->json_accessors, "{\"bufferView\":%d,\"componentType\":%d,\"count\":%zu,\"type\":\"%s\"", view, componentType, count, type);
    if (mn && mx) {
        buf_put(&g->json_accessors, ",\"min\":[", 8);
        for (int i = 0; i < comps; i++) txt(&g->json_accessors, "%s%.6g", i ? "," : "", mn[i]);
        buf_put(&g->json_accessors, "],\"max\":[", 9);
        for (int i = 0; i < comps; i++) txt(&g->json_accessors, "%s%.6g", i ? "," : "", mx[i]);
        buf_put(&g->json_accessors, "]", 1);
    }
    buf_put(&g->json_accessors, "}", 1);
    return g->n_accessors++;
}

static uint8_t *read_file(const char *path, size_t *len) {
    FILE *f = fopen(path, "rb");
    if (!f) return NULL;
    fseek(f, 0, SEEK_END);
    long n = ftell(f);
    fseek(f, 0, SEEK_SET);
    if (n <= 0) { fclose(f); return NULL; }
    uint8_t *d = (uint8_t *)malloc((size_t)n);
    if (fread(d, 1, (size_t)n, f) != (size_t)n) { free(d); fclose(f); return NULL; }
    fclose(f);
    *len = (size_t)n;
    return d;
}

static const char *mime_of(const uint8_t *d, size_t n) {
    if (n >= 8 && d[0] == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
    if (n >= 3 && d[0] == 0xFF && d[1] == 0xD8) return "image/jpeg";
    return NULL;
}

static void str_copy(char *dst, size_t cap, ufbx_string s) {
    size_t n = s.length < cap - 1 ? s.length : cap - 1;
    if (s.data) memcpy(dst, s.data, n);
    dst[n] = 0;
}

/** Texture bytes: embedded content, or the file next to the FBX (absolute, relative, or by file name only). */
static int texture_image(Gltf *g, ufbx_texture *t, const char *base_dir) {
    const uint8_t *data = NULL;
    size_t len = 0;
    uint8_t *owned = NULL;
    if (t->content.size > 0 && t->content.data) {
        data = (const uint8_t *)t->content.data;
        len = t->content.size;
    } else {
        char cand[4][2048];
        int nc = 0;
        char rel[1024];
        str_copy(cand[nc++], sizeof(cand[0]), t->absolute_filename);
        str_copy(cand[nc++], sizeof(cand[0]), t->filename);
        str_copy(rel, sizeof(rel), t->relative_filename);
        for (char *p = rel; *p; p++) if (*p == '\\') *p = '/';
        if (rel[0]) {
            snprintf(cand[nc++], sizeof(cand[0]), "%s/%s", base_dir, rel);
            const char *name = strrchr(rel, '/');
            snprintf(cand[nc++], sizeof(cand[0]), "%s/%s", base_dir, name ? name + 1 : rel);
        }
        for (int i = 0; i < nc && !owned; i++) if (cand[i][0]) owned = read_file(cand[i], &len);
        data = owned;
    }
    if (!data) return -1;
    const char *mime = mime_of(data, len);
    if (!mime) { free(owned); return -1; }
    int view = add_view(g, data, len, 0);
    free(owned);
    if (g->n_images) buf_put(&g->json_images, ",", 1);
    txt(&g->json_images, "{\"bufferView\":%d,\"mimeType\":\"%s\"}", view, mime);
    int img = g->n_images++;
    if (g->n_textures) buf_put(&g->json_textures, ",", 1);
    txt(&g->json_textures, "{\"source\":%d,\"sampler\":0}", img);
    return g->n_textures++;
}

static int add_material(Gltf *g, ufbx_material *m, const char *base_dir) {
    float r = 0.8f, gg = 0.8f, b = 0.8f;
    int tex = -1;
    if (m) {
        ufbx_material_map pbr = m->pbr.base_color, fbx = m->fbx.diffuse_color;
        ufbx_texture *t = pbr.texture ? pbr.texture : fbx.texture;
        if (t) tex = texture_image(g, t, base_dir);
        if (tex < 0) {
            ufbx_vec4 v = pbr.has_value ? pbr.value_vec4 : fbx.value_vec4;
            if (pbr.has_value || fbx.has_value) { r = (float)v.x; gg = (float)v.y; b = (float)v.z; }
        } else { r = gg = b = 1.0f; }
    }
    if (g->n_materials) buf_put(&g->json_materials, ",", 1);
    txt(&g->json_materials, "{\"pbrMetallicRoughness\":{\"baseColorFactor\":[%.4f,%.4f,%.4f,1],\"metallicFactor\":0,\"roughnessFactor\":0.75", r, gg, b);
    if (tex >= 0) txt(&g->json_materials, ",\"baseColorTexture\":{\"index\":%d}", tex);
    buf_put(&g->json_materials, "}}", 2);
    return g->n_materials++;
}

static void mat4(const ufbx_matrix *m, float out[16]) {
    // ufbx column-major 3×4 affine → column-major 4×4.
    out[0] = (float)m->m00; out[1] = (float)m->m10; out[2] = (float)m->m20; out[3] = 0;
    out[4] = (float)m->m01; out[5] = (float)m->m11; out[6] = (float)m->m21; out[7] = 0;
    out[8] = (float)m->m02; out[9] = (float)m->m12; out[10] = (float)m->m22; out[11] = 0;
    out[12] = (float)m->m03; out[13] = (float)m->m13; out[14] = (float)m->m23; out[15] = 1;
}

/** One mesh: returns the glTF mesh index (or -1); sets *skin to a glTF skin index or -1. */
static int add_mesh(Gltf *g, ufbx_mesh *mesh, const int *node_index, const char *base_dir, int *skin_out) {
    *skin_out = -1;
    if (mesh->num_faces == 0 || !mesh->vertex_position.exists) return -1;
    ufbx_skin_deformer *skin = mesh->skin_deformers.count > 0 ? mesh->skin_deformers.data[0] : NULL;
    size_t nmat = mesh->materials.count ? mesh->materials.count : 1;
    size_t cap = mesh->num_triangles * 3;
    float *pos = (float *)malloc(cap * 12), *nrm = (float *)malloc(cap * 12), *uv = (float *)malloc(cap * 8);
    uint16_t *jnt = skin ? (uint16_t *)malloc(cap * 8) : NULL;
    float *wgt = skin ? (float *)malloc(cap * 16) : NULL;
    uint32_t **idx = (uint32_t **)calloc(nmat, sizeof(uint32_t *));
    size_t *icount = (size_t *)calloc(nmat, sizeof(size_t));
    for (size_t k = 0; k < nmat; k++) idx[k] = (uint32_t *)malloc(cap * 4);
    uint32_t tri[512 * 3];
    size_t nv = 0;
    float mn[3] = {1e30f, 1e30f, 1e30f}, mx[3] = {-1e30f, -1e30f, -1e30f};
    for (size_t fi = 0; fi < mesh->num_faces; fi++) {
        ufbx_face face = mesh->faces.data[fi];
        if (face.num_indices > 512) continue;
        uint32_t n = ufbx_triangulate_face(tri, sizeof(tri) / sizeof(tri[0]), mesh, face);
        size_t mat = mesh->face_material.count > fi ? mesh->face_material.data[fi] : 0;
        if (mat >= nmat) mat = 0;
        for (uint32_t k = 0; k < n * 3; k++) {
            uint32_t ix = tri[k];
            ufbx_vec3 p = mesh->vertex_position.values.data[mesh->vertex_position.indices.data[ix]];
            pos[nv * 3] = (float)p.x; pos[nv * 3 + 1] = (float)p.y; pos[nv * 3 + 2] = (float)p.z;
            for (int c = 0; c < 3; c++) {
                float v = pos[nv * 3 + c];
                if (v < mn[c]) mn[c] = v;
                if (v > mx[c]) mx[c] = v;
            }
            if (mesh->vertex_normal.exists) {
                ufbx_vec3 q = mesh->vertex_normal.values.data[mesh->vertex_normal.indices.data[ix]];
                nrm[nv * 3] = (float)q.x; nrm[nv * 3 + 1] = (float)q.y; nrm[nv * 3 + 2] = (float)q.z;
            } else { nrm[nv * 3] = 0; nrm[nv * 3 + 1] = 1; nrm[nv * 3 + 2] = 0; }
            if (mesh->vertex_uv.exists) {
                ufbx_vec2 t = mesh->vertex_uv.values.data[mesh->vertex_uv.indices.data[ix]];
                uv[nv * 2] = (float)t.x; uv[nv * 2 + 1] = (float)(1.0 - t.y);
            } else { uv[nv * 2] = 0; uv[nv * 2 + 1] = 0; }
            if (skin) {
                uint32_t vi = mesh->vertex_indices.data[ix];
                uint16_t ids[4] = {0, 0, 0, 0};
                float ws[4] = {0, 0, 0, 0};
                if (vi < skin->vertices.count) {
                    ufbx_skin_vertex sv = skin->vertices.data[vi];
                    uint32_t cnt = sv.num_weights < 4 ? sv.num_weights : 4;
                    float total = 0;
                    for (uint32_t w = 0; w < cnt; w++) {
                        ufbx_skin_weight sw = skin->weights.data[sv.weight_begin + w];
                        ids[w] = (uint16_t)sw.cluster_index;
                        ws[w] = (float)sw.weight;
                        total += ws[w];
                    }
                    if (total > 0) for (int w = 0; w < 4; w++) ws[w] /= total; else ws[0] = 1;
                } else ws[0] = 1;
                memcpy(jnt + nv * 4, ids, 8);
                memcpy(wgt + nv * 4, ws, 16);
            }
            idx[mat][icount[mat]++] = (uint32_t)nv;
            nv++;
        }
    }
    int result = -1;
    if (nv > 0) {
        int a_pos = add_accessor(g, add_view(g, pos, nv * 12, 34962), 5126, nv, "VEC3", mn, mx, 3);
        int a_nrm = add_accessor(g, add_view(g, nrm, nv * 12, 34962), 5126, nv, "VEC3", NULL, NULL, 0);
        int a_uv = add_accessor(g, add_view(g, uv, nv * 8, 34962), 5126, nv, "VEC2", NULL, NULL, 0);
        int a_j = -1, a_w = -1;
        if (skin) {
            a_j = add_accessor(g, add_view(g, jnt, nv * 8, 34962), 5123, nv, "VEC4", NULL, NULL, 0);
            a_w = add_accessor(g, add_view(g, wgt, nv * 16, 34962), 5126, nv, "VEC4", NULL, NULL, 0);
        }
        if (g->n_meshes) buf_put(&g->json_meshes, ",", 1);
        buf_put(&g->json_meshes, "{\"primitives\":[", 15);
        int first = 1;
        for (size_t k = 0; k < nmat; k++) {
            if (!icount[k]) continue;
            int a_i = add_accessor(g, add_view(g, idx[k], icount[k] * 4, 34963), 5125, icount[k], "SCALAR", NULL, NULL, 0);
            int m = add_material(g, mesh->materials.count > k ? mesh->materials.data[k] : NULL, base_dir);
            if (!first) buf_put(&g->json_meshes, ",", 1);
            first = 0;
            txt(&g->json_meshes, "{\"attributes\":{\"POSITION\":%d,\"NORMAL\":%d,\"TEXCOORD_0\":%d", a_pos, a_nrm, a_uv);
            if (skin) txt(&g->json_meshes, ",\"JOINTS_0\":%d,\"WEIGHTS_0\":%d", a_j, a_w);
            txt(&g->json_meshes, "},\"indices\":%d,\"material\":%d}", a_i, m);
        }
        buf_put(&g->json_meshes, "]}", 2);
        result = g->n_meshes++;
        if (skin && skin->clusters.count > 0) {
            size_t nc = skin->clusters.count;
            float *ibm = (float *)malloc(nc * 64);
            for (size_t c = 0; c < nc; c++) mat4(&skin->clusters.data[c]->geometry_to_bone, ibm + c * 16);
            int a_ibm = add_accessor(g, add_view(g, ibm, nc * 64, 0), 5126, nc, "MAT4", NULL, NULL, 0);
            free(ibm);
            if (g->n_skins) buf_put(&g->json_skins, ",", 1);
            txt(&g->json_skins, "{\"inverseBindMatrices\":%d,\"joints\":[", a_ibm);
            for (size_t c = 0; c < nc; c++) {
                ufbx_node *bone = skin->clusters.data[c]->bone_node;
                int j = bone ? node_index[bone->typed_id] : -1;
                txt(&g->json_skins, "%s%d", c ? "," : "", j < 0 ? 0 : j);
            }
            buf_put(&g->json_skins, "]}", 2);
            *skin_out = g->n_skins++;
        }
    }
    free(pos); free(nrm); free(uv); free(jnt); free(wgt);
    for (size_t k = 0; k < nmat; k++) free(idx[k]);
    free(idx); free(icount);
    return result;
}

static void node_json(Gltf *g, const char *name, size_t name_len, const ufbx_transform *t, const float *matrix, int mesh, int skin,
                      const int *children, int nchildren) {
    if (g->n_nodes) buf_put(&g->json_nodes, ",", 1);
    buf_put(&g->json_nodes, "{\"name\":", 8);
    json_str(&g->json_nodes, name, name_len);
    if (t) {
        txt(&g->json_nodes, ",\"translation\":[%.6g,%.6g,%.6g]", t->translation.x, t->translation.y, t->translation.z);
        txt(&g->json_nodes, ",\"rotation\":[%.8g,%.8g,%.8g,%.8g]", t->rotation.x, t->rotation.y, t->rotation.z, t->rotation.w);
        txt(&g->json_nodes, ",\"scale\":[%.6g,%.6g,%.6g]", t->scale.x, t->scale.y, t->scale.z);
    }
    if (matrix) {
        buf_put(&g->json_nodes, ",\"matrix\":[", 11);
        for (int i = 0; i < 16; i++) txt(&g->json_nodes, "%s%.8g", i ? "," : "", matrix[i]);
        buf_put(&g->json_nodes, "]", 1);
    }
    if (mesh >= 0) txt(&g->json_nodes, ",\"mesh\":%d", mesh);
    if (skin >= 0) txt(&g->json_nodes, ",\"skin\":%d", skin);
    if (nchildren > 0) {
        buf_put(&g->json_nodes, ",\"children\":[", 13);
        for (int i = 0; i < nchildren; i++) txt(&g->json_nodes, "%s%d", i ? "," : "", children[i]);
        buf_put(&g->json_nodes, "]", 1);
    }
    buf_put(&g->json_nodes, "}", 1);
    g->n_nodes++;
}

static void free_gltf(Gltf *g) {
    Buf *bs[] = {&g->json_accessors, &g->json_views, &g->json_meshes, &g->json_nodes, &g->json_skins, &g->json_materials, &g->json_images,
                 &g->json_textures, &g->bin};
    for (size_t i = 0; i < sizeof(bs) / sizeof(bs[0]); i++) free(bs[i]->data);
}

uint8_t *ma_fbx_to_glb(const char *path, size_t *out_len, char *err, size_t err_len) {
    ufbx_load_opts opts;
    memset(&opts, 0, sizeof(opts));
    opts.generate_missing_normals = true;
    opts.ignore_animation = true;
    opts.load_external_files = true;
    opts.target_axes.right = UFBX_COORDINATE_AXIS_POSITIVE_X;
    opts.target_axes.up = UFBX_COORDINATE_AXIS_POSITIVE_Y;
    opts.target_axes.front = UFBX_COORDINATE_AXIS_POSITIVE_Z;
    opts.target_unit_meters = 1;
    opts.space_conversion = UFBX_SPACE_CONVERSION_MODIFY_GEOMETRY;
    ufbx_error error;
    ufbx_scene *scene = ufbx_load_file(path, &opts, &error);
    if (!scene) {
        if (err) snprintf(err, err_len, "%.*s", (int)error.description.length, error.description.data);
        return NULL;
    }
    char base_dir[2048];
    snprintf(base_dir, sizeof(base_dir), "%s", path);
    char *slash = strrchr(base_dir, '/');
    if (slash) *slash = 0; else strcpy(base_dir, ".");

    Gltf g;
    memset(&g, 0, sizeof(g));
    size_t nn = scene->nodes.count;
    int *node_index = (int *)malloc(sizeof(int) * (nn + 1));
    // glTF node order: every non-root FBX node first (index = position), then one extra node per mesh instance.
    int next = 0;
    for (size_t i = 0; i < nn; i++) node_index[i] = scene->nodes.data[i]->is_root ? -1 : next++;
    int base_nodes = next;
    // Meshes (needs node indices for skin joints).
    int *mesh_of = (int *)malloc(sizeof(int) * (nn + 1));
    int *skin_of = (int *)malloc(sizeof(int) * (nn + 1));
    int *extra_of = (int *)malloc(sizeof(int) * (nn + 1));
    for (size_t i = 0; i < nn; i++) {
        mesh_of[i] = -1; skin_of[i] = -1; extra_of[i] = -1;
        ufbx_node *n = scene->nodes.data[i];
        if (n->is_root || !n->mesh) continue;
        mesh_of[i] = add_mesh(&g, n->mesh, node_index, base_dir, &skin_of[i]);
        if (mesh_of[i] >= 0) extra_of[i] = next++;
    }
    // Node JSON in index order.
    int *kids = (int *)malloc(sizeof(int) * (nn + 2));
    for (size_t i = 0; i < nn; i++) {
        ufbx_node *n = scene->nodes.data[i];
        if (n->is_root) continue;
        int nk = 0;
        for (size_t c = 0; c < n->children.count; c++) {
            int ci = node_index[n->children.data[c]->typed_id];
            if (ci >= 0) kids[nk++] = ci;
        }
        if (extra_of[i] >= 0) kids[nk++] = extra_of[i];
        ufbx_transform t = n->local_transform;
        node_json(&g, n->name.data ? n->name.data : "", n->name.length, &t, NULL, -1, -1, kids, nk);
    }
    for (size_t i = 0; i < nn; i++) {
        if (extra_of[i] < 0) continue;
        float m[16];
        mat4(&scene->nodes.data[i]->geometry_to_node, m);
        node_json(&g, "fbx-mesh", 8, NULL, m, mesh_of[i], skin_of[i], NULL, 0);
    }
    // Scene roots: children of the FBX root node.
    Buf json = {0};
    txt(&json, "{\"asset\":{\"version\":\"2.0\",\"generator\":\"MoonAction fbx2glb (ufbx)\"},\"scene\":0,\"scenes\":[{\"nodes\":[");
    int first = 1;
    for (size_t i = 0; i < nn; i++) {
        ufbx_node *n = scene->nodes.data[i];
        if (n->is_root) continue;
        if (n->parent && !n->parent->is_root) continue;
        txt(&json, "%s%d", first ? "" : ",", node_index[i]);
        first = 0;
    }
    txt(&json, "]}],\"nodes\":[");
    buf_put(&json, g.json_nodes.data, g.json_nodes.len);
    txt(&json, "]");
    if (g.n_meshes) { txt(&json, ",\"meshes\":["); buf_put(&json, g.json_meshes.data, g.json_meshes.len); txt(&json, "]"); }
    if (g.n_skins) { txt(&json, ",\"skins\":["); buf_put(&json, g.json_skins.data, g.json_skins.len); txt(&json, "]"); }
    if (g.n_materials) { txt(&json, ",\"materials\":["); buf_put(&json, g.json_materials.data, g.json_materials.len); txt(&json, "]"); }
    if (g.n_images) {
        txt(&json, ",\"images\":["); buf_put(&json, g.json_images.data, g.json_images.len); txt(&json, "]");
        txt(&json, ",\"textures\":["); buf_put(&json, g.json_textures.data, g.json_textures.len); txt(&json, "]");
        txt(&json, ",\"samplers\":[{\"magFilter\":9729,\"minFilter\":9987,\"wrapS\":10497,\"wrapT\":10497}]");
    }
    if (g.n_accessors) { txt(&json, ",\"accessors\":["); buf_put(&json, g.json_accessors.data, g.json_accessors.len); txt(&json, "]"); }
    if (g.n_views) { txt(&json, ",\"bufferViews\":["); buf_put(&json, g.json_views.data, g.json_views.len); txt(&json, "]"); }
    buf_align(&g.bin, 4, 0);
    if (g.bin.len) txt(&json, ",\"buffers\":[{\"byteLength\":%zu}]", g.bin.len);
    txt(&json, "}");
    buf_align(&json, 4, ' ');
    (void)base_nodes;

    // GLB container: header, JSON chunk, BIN chunk.
    Buf glb = {0};
    uint32_t total = 12 + 8 + (uint32_t)json.len + (g.bin.len ? 8 + (uint32_t)g.bin.len : 0);
    uint32_t hdr[3] = {0x46546C67u, 2, total};
    buf_put(&glb, hdr, 12);
    uint32_t jc[2] = {(uint32_t)json.len, 0x4E4F534Au};
    buf_put(&glb, jc, 8);
    buf_put(&glb, json.data, json.len);
    if (g.bin.len) {
        uint32_t bc[2] = {(uint32_t)g.bin.len, 0x004E4942u};
        buf_put(&glb, bc, 8);
        buf_put(&glb, g.bin.data, g.bin.len);
    }
    free(json.data);
    free_gltf(&g);
    free(node_index); free(mesh_of); free(skin_of); free(extra_of); free(kids);
    ufbx_free_scene(scene);
    *out_len = glb.len;
    return glb.data;
}
