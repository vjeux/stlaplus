---- MODULE LooksUpAConstant ----
EXTENDS Integers, Sequences
CONSTANT C
At(f) == f[C]
More(x) == (x + C) * 2 - 1
All(v) == <<v.a[C], v.b[C][v.c], v.b[v.c][C], v.c + C, (v.c + 1) * C, v.c = C, v.c # C, v.a[v.c] > C, v.a[C] = v.a[v.c], C - v.c, At(v.a), More(v.c), v.a[((v.c + C) % 3) + 1], At(v.b)[C], [v EXCEPT !.a[C] = C].a, -C>>
====
