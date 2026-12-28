---- MODULE NamesUseNames ----
\* compiler: -Dstla.compile.way=2
\* Each name uses the two before it, and the last one is asked for before any of them has a value. There is one of each in a question: with one for each use there would be hundreds.
EXTENDS Integers, TLC
VARIABLES x, y
vars == <<x, y>>
Least(S) == CHOOSE m \in S : \A n \in S : m <= n
Next == x < 9 /\ x' = x + 1 /\ y' = (IF x >= 0 THEN LET a == Least({x * x, x + 7})  b == Least({a + x, 3 * a, a})  c == Least({b + a, 2 * b + 1})  d == Least({c + b, c + 9})  e == Least({d + c, d + 8})  f == Least({e + d, e + 7})
          g == Least({f + e, f + 6})  h == Least({g + f, g + 5})  i == Least({h + g, h + 4})  j == Least({i + h, i + 3})  k == Least({j + i, j + 2})  l == Least({k + j, k + 1}) IN Least({l + k, l + a, l + f}) ELSE 0)
Init == x = 0 /\ y = 0
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(x = 9)
Look == PrintT(<<x, y>>)
====
