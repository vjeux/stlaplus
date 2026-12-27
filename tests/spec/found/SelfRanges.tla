---- MODULE SelfRanges ----
(* Operators that use themselves are functions of code. What they pass on and give back has a form, and a number in it has a range: that of the first call, and then what each round adds. After three rounds it has no end on the side where it still grows. So Down gets
   numbers without a lower end, Up without an upper one, and Pair has both inside of a tuple. Turn first gives a number and later a tuple. Large leaves 32 bits only near the end, where TLC reports an overflow. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, a, b, c, d, e
\* function Down: s 0..4, i ..8 gives number
\* function Up: m 0..29, i 0.. gives number
\* function Pair: i ..7, p (2 x number) gives (2 x number)
\* function Turn: i ..5, x any gives any
\* function Large: i ..31, x 0.. gives 0..
RECURSIVE Down(_, _), Up(_, _), Pair(_, _), Turn(_, _), Large(_, _)
Down(i, s) == IF i <= 0 - s THEN i ELSE Down(i - 2, s) + 1
Up(i, m) == IF i >= m THEN i ELSE Up(i + 1 + (i % 3), m) - 1
Pair(p, i) == IF i = 0 THEN p ELSE Pair(<<p[2] - i, p[1] + i>>, i - 1)
Turn(x, i) == IF i = 0 THEN x ELSE Turn(IF i % 2 = 0 THEN <<i, 0>> ELSE i, i - 1)
Large(x, i) == IF i = 0 THEN x ELSE Large(x * 2 + 1, i - 1)
Init == n = 0 /\ a = 0 /\ b = 0 /\ c = <<0, 0>> /\ d = 0 /\ e = 0
Next == /\ n < 60 /\ n' = n + 1
        /\ a' = Down(n % 9, n % 5) /\ b' = Up(n % 4, n % 30) /\ c' = Pair(<<n % 3, a>>, n % 8) /\ d' = Turn(n, n % 6) /\ e' = Large(n % 2, n \div 2 + 1)
====
