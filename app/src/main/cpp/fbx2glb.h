#pragma once
#include <stddef.h>
#include <stdint.h>

/** Converts an FBX file to GLB bytes (malloc'd, caller frees). Returns NULL and fills err on failure. */
uint8_t *ma_fbx_to_glb(const char *path, size_t *out_len, char *err, size_t err_len);
