%@ expected: proof
cnf(reflexive, axiom, r(X, X)).
cnf(symmetric, axiom, (~ r(X, Y) | r(Y, X))).
cnf(transitive, axiom, ~ r(X, Y) | ~ r(Y, Z) | r(X, Z)).
cnf(ab, hypothesis, r(a, b)).
cnf(cb, hypothesis, r(c, b)).
cnf(no, negated_conjecture, ~ r(a, c)).
