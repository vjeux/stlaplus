---- MODULE AsksApartBad ----
\* compiler: -Dstla.compile.after=5 -Dstla.compile.word=1
\* Predicates for initial states that have pieces of code of their own: some miss an answer, others need more numbers at a time than there are registers, and keep them where the first ones write down where they have stopped. To see that: -Dstla.compile.word=1
EXTENDS Naturals, FiniteSets
VARIABLES n, v
Some == {{<<i, j>>, <<j, i>>, <<i, i>>} : i \in 0..3, j \in 0..3}
Init == n \in 0..25 /\ v \in Some
Next == n < 30 /\ n' = n + 1 /\ v' \in {v, IF n % 7 = 0 THEN {<<n % 7, n % 5>>} ELSE v}
Spec == Init /\ [][Next]_<<n, v>> /\ WF_<<n, v>>(Next)
Deep(k) == LET a == (n + k) % 2 b == (n + 1) % 3 c == (n + 2) % 5 d == (n + 3) % 7 e == (n + 4) % 11 f == (n + 5) % 13 g == (n + 6) % 17 h == (n + 7) % 19 i == (n + 8) % 23 j == (n + 9) % 29 l == (n + 10) % 31 o == (n + 11) % 37
           IN (g + (i * (b + (d * (f + (h * (j + (l * (o + (a * (c + (e * (g + (i * (l + (b * (d + (f * (h + (j * o))))))))))))))))))))
P == (<<n % 7, n % 7>> \in v) ~> (n > 20 /\ Cardinality(v) >= 1)
Q == (Deep(0) % 3 = 1) ~> (n = 30 /\ Deep(1) % 2 = 1)
R == (Cardinality(v) = 2 /\ Deep(1) % 5 = 2) ~> (n = 30 \/ <<1, 1>> \in v)
====
