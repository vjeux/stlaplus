// What the library does besides the functions of Z3's own interface. The program around it (bridge.c) gives each context a Z3 of its own, with its own memory, so there is one context here.
#include "api/api_context.h"
#include "util/env_params.h"
#include "util/gparams.h"
#include "util/memory_manager.h"
#include "util/rlimit.h"
#include <new>

extern "C" {

/// Whether another thread wants this Z3 to stop what it does. The program around it knows that, see `system` in translate.txt.
int stla_wanted();

static Z3_context context = nullptr;

static void look() {
    if (stla_wanted())
        Z3_interrupt(context);
}

Z3_context z3x_mk_context() {
    context = Z3_mk_context_rc(nullptr);
    g_look = context ? look : nullptr;
    g_look_after = 1;
    return context;
}

static void nothing(Z3_context, Z3_error_code) {}
/// Errors do not end the program: whoever calls asks for the error code.
void z3x_set_quiet(Z3_context c) { Z3_set_error_handler(c, nothing); }

/// A global parameter that another Z3 has already taken or refused. It has said what there is to say.
void z3x_global_param_too(Z3_string name, Z3_string value) {
    memory::initialize(UINT_MAX);
    try {
        gparams::set(name, value);
        env_params::updt_params();
    }
    catch (z3_exception &) {
    }
}

/// The value of a global parameter, or null if there is none with this name.
Z3_string z3x_global_param(Z3_string name) {
    Z3_string value = nullptr;
    return Z3_global_param_get(name, &value) ? value : nullptr;
}

/// An exception has come out of a function of the interface: Z3 itself only catches its own there. The others are those of the C++ library, when there is no memory left for a string, for example. The original would end the program.
void z3x_escaped() {
    try {
        throw;
    }
    catch (z3_exception & ex) {
        if (context) mk_c(context)->handle_exception(ex);
    }
    catch (std::bad_alloc &) {
        if (context) mk_c(context)->set_error_code(Z3_MEMOUT_FAIL, nullptr);
    }
    catch (std::exception & ex) {
        if (context) mk_c(context)->set_error_code(Z3_EXCEPTION, ex.what());
    }
}

}
