---- MODULE EntryOfAnEntry ----
\* f[x][y] where x and y are other names, numbers, strings or sums, in all combinations: each one has its own place in what the evaluator knows about the expression.
EXTENDS Integers, Sequences
VARIABLES n, out
F == [i \in 0..4 |-> [j \in 0..4 |-> 10 * i + j]]
G == [s \in {"a", "b"} |-> <<s, "x", 7>>]
R == [k \in 1..3 |-> [a |-> k, b |-> <<k, 2 * k>>]]
A(f, x, y) == f[x][y]
B(f, x, y) == <<f[y][x], f[x + 1][y], f[x][y + 1], f[2][y], f[x][3], f[y][y], f[(x + 1) % 3][(y + 2) % 4]>>
C(g, s, i) == <<g[s][i], g["a"][i], g[s][3], g["b"][2]>>
D(r, i, j) == <<r[i].a, r[i].b[j], r[j].b[i], r[2].b[1], r[i]["a"], r[j]["b"][i]>>
E(f, x, y) == IF f[x][y] = f[y][x] THEN "same" ELSE IF f[x][y] < f[y][x] THEN "less" ELSE "more"
H(f, x, y) == LET z == f[x][y] IN <<z, f[y][z % 5], f[z % 5][x]>>
Init == n = 0 /\ out = <<>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<A(F, n, 3 - n), B(F, n, 3 - n), C(G, IF n % 2 = 0 THEN "a" ELSE "b", n + 1), IF n < 2 THEN D(R, n + 1, 2 - n) ELSE <<>>, E(F, n, 2), E(F, n, 1), H(F, n, 2)>>
====
