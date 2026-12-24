// `assert` with `__FILE__` and `__LINE__`. Newer versions of the GNU C library have `__builtin_FILE()` there, so that the
// translated files would depend on the version. No guard: each `#include` looks at `NDEBUG` again.
#include_next <assert.h>
#if defined __cplusplus && !defined NDEBUG
#undef assert
#define assert(expr) (static_cast<bool>(expr) ? void(0) : __assert_fail(#expr, __FILE__, __LINE__, __extension__ __PRETTY_FUNCTION__))
#endif
