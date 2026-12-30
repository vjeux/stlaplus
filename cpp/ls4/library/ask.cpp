// LS4 as a part of another program: a question comes as tokens and not as a text in a file. See ask.c for the rest.
#include "mtl/Vec.h"
#include "core/Solver.h"
#include "core/Trp2Spec.h"
#include <stdio.h>

int main(int argc, char** argv);

extern "C" {

/// What `ls4` does with a problem on its standard input. The tokens and the names are those of `nextTold` in Trp2Spec.cc. The answer goes to the standard output, as always.
void ls4x_run(unsigned char const * tokens, char const * names) {
    static char name[] = "ls4";
    char * argv[] = {name, 0};
    Minisat::told = tokens;
    Minisat::told_names = names;
    main(1, argv);
}

/// Where the limit is. It has to be set before `ls4x_run`. Another thread writes 1 there if nobody wants the answer any more.
uint64_t * ls4x_limit() { return &Minisat::work_limit; }

/// An exception that nobody caught. LS4 has none: its function `main` catches all of them.
void ls4x_escaped() { printf("*** exception\n"); }

}
