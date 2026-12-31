---- MODULE SumsWithAConstant ----
EXTENDS Integers, Sequences
CONSTANT C
At(f, x) == f[x + C]
Is(x, y) == IF x + C = y THEN "same" ELSE IF x + C < y THEN "less" ELSE IF y > C + x THEN "more" ELSE "none"
All(v) == <<v.a[v.c + C], v.b[v.c][C + 1], v.b[1 + C][v.c + 1], v.c + C = 4, v.c + C # 4, v.c + C < 4, 4 >= C + v.c, v.a[v.c + C] = v.a[C + 1], At(v.a, v.c), Is(v.c, 3), Is(1, v.c + 1), v.a[(v.c * C) - (C - 1)], [v EXCEPT !.a[v.c + C] = @ + C].a, Len(v.a) - C = v.c + C, -C + 5 = v.c>>
====
