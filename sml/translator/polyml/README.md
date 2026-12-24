# Typed trees from Poly/ML

The translator does not parse or type ML itself. It reads what the ML compiler knows: a Poly/ML 5.9.1 with
the changes in this directory writes the typed parse tree of every program that it compiles.

- `DUMPSIG.sml` belongs into `mlsource/MLCompiler`, `DUMP_PARSETREE.sml` into `mlsource/MLCompiler/ParseTree`.
- `typed-trees.patch` holds the changes to files of Poly/ML.

Build it like Poly/ML (`./configure --enable-intinf-as-int --enable-compact32bit --with-gmp`, `make`, then
`make compiler` and `make install`). If `elfexport.cpp` does not compile with new Linux headers, add
`CXXFLAGS="-O3 -D_Static_assert=static_assert"` to each `make`.

With the environment variable `POLY_DUMP=FILE` set, the compiler appends the trees to that file. Building Isabelle's
`Pure` and the TLA+ session with it gives the trees of all ML code, also of the ML inside of the theory files after its
antiquotations are expanded. Building the basis library (`bootstrap/Stage6.sml`) gives those of the library.

Poly/ML and these changes are under the GNU Lesser General Public License 2.1, see `COPYING`.
