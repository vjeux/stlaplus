// Z3 as a part of another program: a question comes as tokens and not as a text in a file. See ask.c for the rest.
#include <iostream>
#include "util/env_params.h"
#include "util/gparams.h"
#include "util/memory_manager.h"
#include "util/util.h"
#include "parsers/smt2/smt2parser.h"
#include "parsers/smt2/smt2scanner.h"
#include "muz/fp/dl_cmds.h"
#include "cmd_context/extra_cmds/dbg_cmds.h"
#include "cmd_context/extra_cmds/proof_cmds.h"
#include "opt/opt_cmds.h"
#include "cmd_context/extra_cmds/polynomial_cmds.h"
#include "cmd_context/extra_cmds/ff_certificate_cmds.h"
#include "cmd_context/extra_cmds/subpaving_cmds.h"
#include "smt/smt2_extra_cmds.h"
#include "smt/smt_solver.h"

extern "C" {

static cmd_context * g_asked = nullptr;

/// What `z3 -smt2 -v:0 AUTO_CONFIG=false smt.MBQI=true FILE` does before it opens the file.
void z3x_begin() {
    memory::initialize(0);
    set_verbosity_level(0);
    gparams::set("AUTO_CONFIG", "false");
    gparams::set("smt.MBQI", "true");
    env_params::updt_params();
    memory::exit_when_out_of_memory(true, "(error \"out of memory\")");
    g_asked = new cmd_context();
    g_asked->set_solver_factory(mk_smt_strategic_solver_factory());
    install_dl_cmds(*g_asked);
    install_dbg_cmds(*g_asked);
    install_polynomial_cmds(*g_asked);
    install_ff_certificate_cmds(*g_asked);
    install_subpaving_cmds(*g_asked);
    install_opt_cmds(*g_asked);
    install_smt2_extra_cmds(*g_asked);
    install_proof_cmds(*g_asked);
}

/// Commands as tokens, and the names in them, see `scan_told` in smt2scanner.cpp. The answers go to the standard output, as always. `after` 1: gets ready for the first declaration, 2: says what the search did.
void z3x_ask(unsigned char const * tokens, char const * names, int after) {
    smt2::scanner::g_told = tokens;
    smt2::scanner::g_told_names = names;
    parse_smt2_commands(*g_asked, std::cin);
    if (after == 1)
        g_asked->m();
    if (after == 2)
        g_asked->display_statistics(false, 0);
}

/// Where the limit is: another thread writes 0 there if nobody wants the answer any more.
uint64_t * z3x_limit() { return &g_work_limit; }

/// An exception that nobody caught, as in the function `main` of Z3.
void z3x_escaped() {
    try {
        throw;
    }
    catch (z3_exception & ex) {
        std::cerr << "ERROR: " << ex.what() << "\n";
    }
}

}
