fof(assoc, axiom, ! [X, Y, Z] : f(f(X, Y), Z) = f(X, f(Y, Z))).
fof(unit, axiom, ! [X] : f(e, X) = X).
fof(inv, axiom, ! [X] : ? [Y] : f(Y, X) = e).
fof('a name with \'s', axiom, a != b).
fof(quoted, axiom, 'It\'s \\ quoted' = g("an \"object\"", -12, 3.5e+2, 7/8)).
fof(c, conjecture, ? [X] : f(X, a) = e).
