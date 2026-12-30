// The Rust engine (mobile/engine/src/ios.rs). A handle is freed once, and used from one thread at a time.
#include <stddef.h>

void *speaknib_load_model(const char *path);
void speaknib_free_model(void *model);
void *speaknib_start(const void *model, const char *lang);
char *speaknib_push(void *dictation, const float *pcm, size_t n);
char *speaknib_finish(void *dictation);
void speaknib_free(void *dictation);
void speaknib_free_text(char *text);
