(* Writes small modules that tlapm refuses, or complains about, each in its own way:

     messages.exe DIR        prints the paths of the modules

   They reach the messages that the examples and tests of tlapm never show: mistakes in proof methods, in the structure of
   proofs, in references to parts of expressions, in instances and so on. *)

(** The first of the names is the module, the others are for it only. Without a first line starting with EXTENDS there is none. *)
let cases : (string * string) list =
  let theorem ?(ext = "TLAPS") name defs proof = (name, Printf.sprintf "EXTENDS %s\n%s\nTHEOREM TRUE\n%s\n" ext defs proof) in
  let by name def use = theorem name (def ^ "\nOther == 1") ("BY " ^ use) in
  let reference name e = (name, Printf.sprintf {|EXTENDS Naturals, TLAPS
CONSTANTS c, S
F(a) == \A x \in {1, a}, y \in S : x = a /\ y > 0
G == LET y == 1 + 2 z(u) == u * 2 IN y + z(3)
H == {x \in S : x > 0}
K == {x + y : x \in S, y \in {1}}
L == lab:: (1 + 2)
M(a) == \A x \in S : lab(x):: (x > a)
N == CASE c = 1 -> 2 [] c = 2 -> 3 [] OTHER -> 4
O == [a |-> 1, b |-> 2]
P == [x \in S |-> x + 1]
Q == [P EXCEPT ![1] = 2, ![2] = 3]
R == IF c = 1 THEN 2 ELSE 3
T == <<1, 2, 3>>
U == CHOOSE x \in S : x > 0
V == CHOOSE x : x > 0
W == \E x : x = c
X == /\ c = 1
     /\ c = 2
     /\ \/ c = 3
        \/ c = 4
Y == "text"
Z == [a : S, b : S]
AA == [S -> S]
BB == P[1]
CC == O.a
DD == S \X S
EE == {1, 2, 3}
FF == 5
THEOREM Thm == ASSUME NEW n \in Nat, n > 1, c = 1 PROVE n > 0
  OBVIOUS
THEOREM Plain == ASSUME c = 1, c = 2 PROVE c = 3
  OBVIOUS
THEOREM %s = 1
  OBVIOUS
|} e) in
  let action name decl goal proof = (name, Printf.sprintf "EXTENDS TLAPS, Integers\nCONSTANT C(_), k\nVARIABLES x, y\n%s\nTHEOREM %s\n%s\n" decl goal proof) in
  let steps name text = (name, "EXTENDS Naturals, TLAPS\nCONSTANT c, S\nDef == 1\nTHEOREM Named == c = c OBVIOUS\n" ^ text) in
  [
    (* proof methods *)
    by "ProverUnknown" {|A == TRUE (*{ by (prover:"foo") }*)|} "A";
    by "ProverUnknownArg" {|A(X) == TRUE (*{ by (prover:@) }*)|} {|A("foo")|};
    by "ProverMissing" {|A == TRUE (*{ by (timeout:3) }*)|} "A";
    by "ProverMissingTactic" {|A == TRUE (*{ by (tactic:"auto") }*)|} "A";
    by "ProverNumber" {|A == TRUE (*{ by (prover:3) }*)|} "A";
    by "ProverArgNumber" {|A(X) == TRUE (*{ by (prover:@) }*)|} "A(3)";
    by "ProverArgNone" {|A == TRUE (*{ by (prover:@) }*)|} "A";
    by "TooMany" {|A(X, Y) == TRUE (*{ by (prover:"zenon"; timeout:@) }*)|} "A(1, 2)";
    by "TooMany2" {|A(X) == TRUE (*{ by (prover:"zenon") }*)|} "A(1)";
    by "TimeoutNone" {|A == TRUE (*{ by (prover:"zenon"; timeout:@) }*)|} "A";
    by "TimeoutSet" {|A(X) == TRUE (*{ by (prover:"zenon"; timeout:@) }*)|} "A({1})";
    by "TimeoutText" {|A(X) == TRUE (*{ by (prover:"zenon"; timeout:@) }*)|} {|A("abc")|};
    by "TimeoutBudgetZenon" {|A == TRUE (*{ by (prover:"zenon"; timeout:"r5") }*)|} "A";
    by "TimeoutBudget" {|A == TRUE (*{ by (prover:"smt3"; timeout:"r5") }*)|} "A";
    by "TimeoutBudgetTiny" {|A == TRUE (*{ by (prover:"z3"; timeout:"r0.0000000001") }*)|} "A";
    by "TimeoutBudgetHuge" {|A == TRUE (*{ by (prover:"smt2z3"; timeout:"r1e300") }*)|} "A";
    by "TimeoutBudgetZero" {|A == TRUE (*{ by (prover:"smt"; timeout:"r0") }*)|} "A";
    by "TimeoutBudgetBad" {|A == TRUE (*{ by (prover:"smt"; timeout:"rx") }*)|} "A";
    by "TimeoutBudgetNegative" {|A == TRUE (*{ by (prover:"smt"; timeout:"r-3") }*)|} "A";
    by "TimeoutBudgetEmpty" {|A == TRUE (*{ by (prover:"smt"; timeout:"") }*)|} "A";
    by "TimeoutBudgetNan" {|A == TRUE (*{ by (prover:"smt"; timeout:"rnan") }*)|} "A";
    by "TacticNumber" {|A == TRUE (*{ by (prover:"isabelle"; tactic:3) }*)|} "A";
    by "TacticArgNumber" {|A(X) == TRUE (*{ by (prover:"isabelle"; tactic:@) }*)|} "A(3)";
    by "TacticNone" {|A == TRUE (*{ by (prover:"isabelle"; tactic:@) }*)|} "A";
    by "TacticTwo" {|A(X) == TRUE (*{ by (prover:"isabelle"; tactic:@; timeout:@) }*)|} {|A("auto")|};
    by "KeywordUnknown" {|A == TRUE (*{ by (prover:"zenon"; foo:"x") }*)|} "A";
    by "PragmaBad1" {|A == TRUE (*{ by (prover "zenon") }*)|} "A";
    by "PragmaBad2" {|A == TRUE (*{ by () }*)|} "A";
    by "PragmaBad3" {|A == TRUE (*{ foo (prover:"zenon") }*)|} "A";
    by "PragmaBad4" {|A == TRUE (*{ by (prover:"zenon") }*) + 1|} "A";
    by "PragmaBad5" {|A == TRUE (*{ by (prover:"zenon"; timeout:-1) }*)|} "A";
    by "PragmaBad6" {|A == TRUE (*{ by (prover:"zenon"; timeout:1.5) }*)|} "A";
    by "PragmaOpen" {|A == TRUE (*{ by (prover:"zenon")|} "A";
    by "PragmaTwice" {|A == TRUE (*{ by (prover:"zenon") }*)
B == TRUE (*{ by (prover:"isabelle") }*)|} "A, B";
    by "ProverNames1" {|A == TRUE (*{ by (prover:"cooper") }*)|} "A";
    by "ProverNames2" {|A == TRUE (*{ by (prover:"fail") }*)|} "A";
    by "ProverNames3" {|A == TRUE (*{ by (prover:"trivial") }*)|} "A";
    by "ProverNames4" {|A == TRUE (*{ by (prover:"tptp"; timeout:2.5) }*)|} "A";
    by "ProverNames5" {|A == TRUE (*{ by (prover:"yices"; timeout:2) }*)|} "A";
    by "ProverNames6" {|A == TRUE (*{ by (prover:"verit") }*)|} "A";
    by "ProverNames7" {|A == TRUE (*{ by (prover:"spass"; timeout:0) }*)|} "A";
    by "ProverNames8" {|A == TRUE (*{ by (prover:"cvc3") }*)|} "A";
    by "ProverNames9" {|A == TRUE (*{ by (prover:"yices3") }*)|} "A";
    by "ProverNames10" {|A == TRUE (*{ by (prover:"cvc5"; timeout:1e2) }*)|} "A";
    by "ProverNames11" {|A == TRUE (*{ by (prover:"zipper") }*)|} "A";
    by "ProverNames12" {|A == TRUE (*{ by (prover:"levelcomparison") }*)|} "A";
    by "ProverNames13" {|A == TRUE (*{ by (prover:"enabledrules") }*)|} "A";
    by "ProverNames14" {|A == TRUE (*{ by (prover:"enabledrewrites") }*)|} "A";
    by "ProverNames15" {|A == TRUE (*{ by (prover:"enabledaxioms") }*)|} "A";
    by "ProverNames16" {|A == TRUE (*{ by (prover:"lambdify") }*)|} "A";
    by "ProverNames17" {|A == TRUE (*{ by (prover:"autouse") }*)|} "A";
    by "ProverNames18" {|A == TRUE (*{ by (prover:"expandcdot") }*)|} "A";
    by "ProverNames19" {|A == TRUE (*{ by (prover:"expandenabled") }*)|} "A";
    by "ProverNames20" {|A == TRUE (*{ by (prover:"ls4") }*)|} "A";
    (* the structure of proofs *)
    steps "ProofInside" "THEOREM TRUE\n<1>1. TRUE OBVIOUS\nPROOF <1>2. TRUE OBVIOUS\n<1> QED OBVIOUS\n";
    steps "ProofTwice" "THEOREM TRUE\nPROOF\nPROOF\n<1> QED OBVIOUS\n";
    steps "PlusInside" "THEOREM TRUE\n<1>1. TRUE OBVIOUS\n<+>2. TRUE OBVIOUS\n<1> QED OBVIOUS\n";
    steps "PlusFirst" "THEOREM TRUE\n<+>1. TRUE\n  <+>1. TRUE OBVIOUS\n  <*>2. QED OBVIOUS\n<1> QED OBVIOUS\n";
    steps "StarInside" "THEOREM TRUE\nPROOF\n<*>1. TRUE OBVIOUS\n<*>2. TRUE\n  PROOF <*>1. TRUE OBVIOUS\n  <*> QED OBVIOUS\n<*> QED OBVIOUS\n";
    steps "StarFirst" "THEOREM TRUE\n<*>1. TRUE OBVIOUS\n<*> QED OBVIOUS\n";
    steps "LeafObvious" "THEOREM TRUE\n<1>1. TRUE OBVIOUS OBVIOUS\n<1> QED OBVIOUS\n";
    steps "LeafBy" "THEOREM TRUE\n<1>1. TRUE OBVIOUS BY DEF Def\n<1> QED OBVIOUS\n";
    steps "LeafOmitted" "THEOREM TRUE\n<1>1. TRUE OBVIOUS OMITTED\n<1> QED OBVIOUS\n";
    steps "NoQed" "THEOREM TRUE\n<1>1. TRUE OBVIOUS\n<1>2. TRUE OBVIOUS\n";
    steps "NoQedInside" "THEOREM TRUE\n<1>1. TRUE\n  <2>1. TRUE OBVIOUS\n<1>2. QED OBVIOUS\n";
    steps "NoQedDeep" "THEOREM TRUE\n<1>1. TRUE\n  <2>1. TRUE\n    <3>1. TRUE OBVIOUS\n<1>2. QED OBVIOUS\n";
    steps "ExtraStep" "THEOREM TRUE\n<1> QED OBVIOUS\n<1>2. TRUE OBVIOUS\n";
    steps "ExtraLeaf" "THEOREM TRUE OBVIOUS OBVIOUS\n";
    steps "ExtraLeafBy" "THEOREM TRUE BY DEF Def BY DEF Def\n";
    steps "LevelDown" "THEOREM TRUE\n<3>1. TRUE\n  <2>1. TRUE OBVIOUS\n  <2> QED OBVIOUS\n<3> QED OBVIOUS\n";
    steps "SameName" "THEOREM TRUE\n<1>1. TRUE OBVIOUS\n<1>1. TRUE OBVIOUS\n<1> QED BY <1>1\n";
    steps "OwnStep" "THEOREM TRUE\n<1>1. TRUE BY <1>1\n<1> QED BY <1>2\n";
    steps "LaterStep" "THEOREM TRUE\n<1>1. TRUE BY <1>2\n<1>2. TRUE OBVIOUS\n<1> QED OBVIOUS\n";
    steps "InnerStep" "THEOREM TRUE\n<1>1. TRUE\n  <2>1. TRUE OBVIOUS\n  <2> QED OBVIOUS\n<1> QED BY <2>1\n";
    steps "CaseStep" "THEOREM TRUE\n<1>1. CASE c = 1 OBVIOUS\n<1>2. QED BY <1>1, <1>3\n";
    steps "CaseAlone" "THEOREM TRUE\n<1>1. CASE BY <1>1\n<1> QED OBVIOUS\n";
    steps "QedName" "THEOREM TRUE\n<1>1. TRUE OBVIOUS\n<1>a. QED BY <1>a\n";
    steps "ProofNoLevel" "THEOREM TRUE\n<>1. TRUE OBVIOUS\n<1> QED OBVIOUS\n";
    steps "TakeNoAll" "THEOREM c = 1\n<1> TAKE x\n<1> QED OBVIOUS\n";
    steps "TakeBounded" "THEOREM \\A x : x = x\n<1> TAKE x \\in S\n<1> QED OBVIOUS\n";
    steps "TakeUnbounded" "THEOREM \\A x \\in S : x = x\n<1> TAKE x\n<1> QED OBVIOUS\n";
    steps "TakeOther" "THEOREM \\A x \\in S : x = x\n<1> TAKE y \\in {1}\n<1> QED OBVIOUS\n";
    steps "TakeMany" "THEOREM \\A x \\in S : x = x\n<1> TAKE x \\in S, y \\in S\n<1> QED OBVIOUS\n";
    steps "TakeFew" "THEOREM \\A x, y \\in S : x = y\n<1> TAKE x \\in S\n<1> TAKE z \\in S\n<1> QED OBVIOUS\n";
    steps "TakeDef" "Dd == \\A x \\in S : x = x\nTHEOREM Dd\n<1> TAKE x \\in S\n<1> QED OBVIOUS\n";
    steps "TakeTuple" "THEOREM \\A x \\in S \\X S : x = x\n<1> TAKE <<a, b>> \\in S \\X S\n<1> QED OBVIOUS\n";
    steps "WitnessNone" "THEOREM c = 1\n<1> WITNESS 1\n<1> QED OBVIOUS\n";
    steps "WitnessOther" "THEOREM \\E x \\in S : x = x\n<1> WITNESS 1 \\in {1}\n<1> QED OBVIOUS\n";
    steps "WitnessPlain" "THEOREM \\E x \\in S : x = x\n<1> WITNESS 1\n<1> QED OBVIOUS\n";
    steps "WitnessBounded" "THEOREM \\E x : x = x\n<1> WITNESS 1 \\in S\n<1> QED OBVIOUS\n";
    steps "WitnessMany" "THEOREM \\E x \\in S : x = x\n<1> WITNESS 1 \\in S, 2 \\in S\n<1> QED OBVIOUS\n";
    steps "HaveNone" "THEOREM c = 1\n<1> HAVE c = 2\n<1> QED OBVIOUS\n";
    steps "HaveOther" "THEOREM c = 1 => c = 2\n<1> HAVE c = 3\n<1> QED OBVIOUS\n";
    steps "UseConstant" "THEOREM c = 1\n<1> USE DEF c\n<1> QED OBVIOUS\n";
    steps "HideConstant" "THEOREM c = 1\n<1> HIDE DEF c\n<1> QED OBVIOUS\n";
    steps "ByConstant" "THEOREM c = 1\nBY DEF c\n";
    steps "ByUndefined" "THEOREM c = 1\nBY DEF nothing\n";
    steps "ByStandard" "THEOREM c = 1\nBY DEF +, Nat, \\div\n";
    steps "ByModule" "THEOREM c = 1\nBY DEF MODULE Naturals, MODULE Nope\n";
    steps "ByFactUndefined" "THEOREM c = 1\nBY nothing\n";
    steps "ByOnly" "THEOREM c = 1\nBY ONLY Named DEF Def\n";
    steps "HideNothing" "THEOREM c = 1\n<1> HIDE c = 2\n<1> QED OBVIOUS\n";
    steps "HideFact" "THEOREM c = 1\n<1> USE c = c\n<1> HIDE c = c\n<1> QED OBVIOUS\n";
    steps "HideUndefined" "THEOREM c = 1\n<1> HIDE DEF nothing\n<1> QED OBVIOUS\n";
    steps "ModuleUse" "USE DEF c\nTHEOREM c = 1 OBVIOUS\n";
    steps "ModuleHide" "HIDE DEF c\nTHEOREM c = 1 OBVIOUS\n";
    steps "ModuleHideFact" "HIDE c = 7\nTHEOREM c = 1 OBVIOUS\n";
    steps "ModuleUseUndefined" "USE nothing DEF nothing\nTHEOREM c = 1 OBVIOUS\n";
    steps "PickTuple" "THEOREM c = 1\n<1> PICK <<a, b>> \\in S \\X S : a = b OBVIOUS\n<1> QED OBVIOUS\n";
    steps "PickNone" "THEOREM c = 1\n<1> PICK x : FALSE\n<1> QED OBVIOUS\n";
    steps "DefineTwice" "THEOREM c = 1\n<1> DEFINE Def == 2\n<1> DEFINE Def == 3\n<1> QED BY DEF Def\n";
    steps "DefineInstance" "THEOREM c = 1\n<1> DEFINE I == INSTANCE Nope\n<1> QED OBVIOUS\n";
    steps "SufficesNew" "THEOREM c = 1\n<1> SUFFICES ASSUME NEW x \\in S, NEW CONSTANT y, NEW STATE z, NEW ACTION u, NEW TEMPORAL v PROVE x = y OBVIOUS\n<1> QED OBVIOUS\n";
    steps "ProofOfAxiom" "AXIOM c = 1 OBVIOUS\nTHEOREM c = 1 OBVIOUS\n";
    steps "NewAgain" "THEOREM ASSUME NEW c PROVE c = 1 OBVIOUS\n";
    steps "NewTwice" "THEOREM ASSUME NEW q, NEW q PROVE q = 1 OBVIOUS\n";
    steps "NestedAssume" "THEOREM ASSUME ASSUME c = 1 PROVE c = 2, NEW P(_, _), NEW Q(_) \\in S PROVE P(1, 2) OBVIOUS\n";
    (* parts of expressions *)
    reference "RefNumber" "F(1)!1"; reference "RefNumberTwo" "F(1)!2"; reference "RefNumberFar" "F(1)!5"; reference "RefLeft" "F(1)!<<"; reference "RefRight" "F(1)!>>";
    reference "RefDown" "F(1)!:"; reference "RefAt" "F(1)!@"; reference "RefAtParts" "F(1)!(1, 2)!1"; reference "RefArgs" "F(1)!(1)"; reference "RefArgsMany" "F(1)!(1, 2, 3)";
    reference "RefLabelNone" "F(1)!foo"; reference "RefLet" "G!y"; reference "RefLetDown" "G!y!:"; reference "RefLetDownPart" "G!y!:!2"; reference "RefLetOther" "G!foo"; reference "RefLetArgs" "G!z(4)!1";
    reference "RefLetArgsFew" "G!z!1"; reference "RefLetNumber" "G!1!1"; reference "RefLetNumberFar" "G!2"; reference "RefNotLet" "F(1)!:!y"; reference "RefSet" "H!1"; reference "RefSetArg" "H!(3)";
    reference "RefSetArgs" "H!(3, 4)"; reference "RefSetAt" "H!@!1"; reference "RefSetOf" "K!2"; reference "RefSetOfArgs" "K!(1, 2)!1"; reference "RefSetOfFew" "K!(1)"; reference "RefLabel" "L!lab!1";
    reference "RefLabelArg" "L!lab(1)"; reference "RefLabelNumber" "L!lab!3"; reference "RefLabelBound" "M(1)!lab(5)!2"; reference "RefLabelBoundNone" "M(1)!lab"; reference "RefLabelBoundMany" "M(1)!lab(1, 2)";
    reference "RefCase" "N!1!2"; reference "RefCaseOther" "N!3!2"; reference "RefCaseOtherLeft" "N!3!1"; reference "RefCaseFar" "N!4"; reference "RefRecord" "O!2"; reference "RefRecordFar" "O!3";
    reference "RefFunction" "P!1"; reference "RefFunctionArg" "P!(7)"; reference "RefExcept" "Q!2"; reference "RefExceptFirst" "Q!1!1"; reference "RefExceptFar" "Q!4"; reference "RefIf" "R!3"; reference "RefIfFar" "R!4";
    reference "RefTuple" "T!3"; reference "RefTupleFar" "T!4"; reference "RefTupleArg" "T!(1)"; reference "RefTupleAt" "T!@"; reference "RefChoose" "U!(3)"; reference "RefChooseSet" "U!1"; reference "RefChooseNone" "V!1";
    reference "RefChooseArgs" "U!(3, 4)"; reference "RefExists" "W!(3)"; reference "RefExistsNone" "W!1"; reference "RefList" "X!3!2"; reference "RefListFar" "X!3!3"; reference "RefText" "Y!1"; reference "RefTextDown" "Y!:";
    reference "RefRecords" "Z!2"; reference "RefFunctions" "AA!2"; reference "RefApply" "BB!1!1"; reference "RefApplyArg" "BB!2"; reference "RefField" "CC!2"; reference "RefTimes" "DD!1"; reference "RefEnum" "EE!2";
    reference "RefNumberNone" "FF!1"; reference "RefTheoremNew" "Thm!1"; reference "RefTheoremFact" "Thm!2"; reference "RefTheoremOutside" "Thm!3"; reference "RefTheoremGoal" "Thm!4"; reference "RefTheoremFar" "Thm!5";
    reference "RefPlain" "Plain!2!1"; reference "RefPlainGoal" "Plain!3!2"; reference "RefConstant" "c!1"; reference "RefUnknown" "Nope!1"; reference "RefUnknownDown" "Nope!:"; reference "RefUnknownAt" "Nope!@";
    reference "RefUnknownArgs" "Nope!(1)"; reference "RefUnknownLeft" "Nope!<<"; reference "RefUnknownLabel" "Nope!foo"; reference "RefUnknownDeep" "Nope!foo!1"; reference "RefUnknownName" "Nope"; reference "RefUnknownApply" "Nope(1)!bar(2)!baz";
    ("LabelParameter", "EXTENDS Naturals\nCONSTANT S\nF == \\A x \\in S : lab(z):: x > 0\nTHEOREM F!lab(1) OBVIOUS\n");
    ("LabelParameterOther", "EXTENDS Naturals\nCONSTANT S\nF == \\A x \\in S : lab(S):: x > 0\nTHEOREM F!lab(1) OBVIOUS\n");
    ("LabelTwice", "EXTENDS Naturals\nCONSTANT S\nF == lab:: \\A x \\in S : lab(x):: x > 0\nTHEOREM F!lab!lab(1) OBVIOUS\n");
    (* instances *)
    ("NoModule", "EXTENDS Nope\nTHEOREM TRUE OBVIOUS\n"); ("NoInstance", "INSTANCE Nope\nTHEOREM TRUE OBVIOUS\n"); ("NoInstanceNamed", "I == INSTANCE Nope\nTHEOREM I!A OBVIOUS\n");
    ("NoInstanceLocal", "LOCAL INSTANCE Nope\nTHEOREM TRUE OBVIOUS\n"); ("NoInstanceLet", "A == LET I == INSTANCE Nope IN I!x\nTHEOREM A OBVIOUS\n");
    ("InstanceLet", "EXTENDS Naturals\nCONSTANT c\nVARIABLE v\nA == LET I == INSTANCE MsgParts WITH d <- c IN I!Double\nTHEOREM A = c + c BY DEF A\n");
    ("InstanceOtherParameter", "EXTENDS Naturals\nVARIABLE v\nI == INSTANCE MsgParts WITH d <- 1, e <- 2\nTHEOREM I!Double = 2 BY DEF I!Double\n");
    ("InstanceNoParameter", "EXTENDS Naturals\nI == INSTANCE MsgParts WITH d <- 1\nTHEOREM I!Double = 2 BY DEF I!Double\n");
    ("InstanceTwice", "EXTENDS Naturals\nVARIABLE v\nI == INSTANCE MsgParts WITH d <- 1, d <- 2\nTHEOREM I!Double = 2 BY DEF I!Double\n");
    ("InstanceParametric", "EXTENDS Naturals\nVARIABLE v\nI(d) == INSTANCE MsgParts\nTHEOREM I(1)!Double = 2 BY DEF I!Double\nTHEOREM I(1)!Ax BY I(1)!Ax\n");
    ("InstanceParametricStrong", "EXTENDS Naturals\nVARIABLE v\nI(d, n) == INSTANCE MsgParts\nTHEOREM I(1, 2)!Double = 2 BY I(1, 2)!Th DEF I!Double\n");
    ("InstanceVariable", "EXTENDS Naturals\nVARIABLE w\nI == INSTANCE MsgParts WITH d <- 1, v <- w + 1\nTHEOREM ENABLED I!Next BY ExpandENABLED DEF I!Next\nTHEOREM I!Next => w' = w BY DEF I!Next\n");
    ("InstanceUnnamed", "EXTENDS Naturals\nVARIABLE v\nINSTANCE MsgParts WITH d <- 3\nTHEOREM Double = 6 BY Th DEF Double\n");
    ("InstanceStandard", "EXTENDS Naturals\nI == INSTANCE Sequences\nTHEOREM I!Len(<<1>>) = 1 OBVIOUS\n");
    ("InstanceOperator", "EXTENDS Naturals\nVARIABLE v\nI == INSTANCE MsgParts WITH d <- 1, Op <- 3\nTHEOREM I!Double = 2 BY DEF I!Double\n");
    ("InstanceInner", "EXTENDS Naturals\n---- MODULE InstanceInnerPart ----\nCONSTANT q\nB == q + 1\nTHEOREM B = q + 1 BY DEF B\n====\nI == INSTANCE InstanceInnerPart WITH q <- 2\nTHEOREM I!B = 3 BY DEF I!B\n");
    ("ExtendsTwice", "EXTENDS MsgLoopA, MsgLoopB\nTHEOREM TRUE OBVIOUS\n"); ("ExtendsBroken", "EXTENDS MsgBroken\nTHEOREM TRUE OBVIOUS\n"); ("ExtendsOtherName", "EXTENDS MsgOtherName\nTHEOREM TRUE OBVIOUS\n");
    ("DefinedTwice", "EXTENDS Naturals\nA == 1\nA == 2\nCONSTANT A\nTHEOREM A = 2 BY DEF A\n"); ("DefinedStandard", "EXTENDS Naturals\nx + y == x\nNat == 3\nTHEOREM Nat = 3 BY DEF Nat\n");
    ("RecursiveNever", "EXTENDS Naturals\nRECURSIVE Fact(_)\nTHEOREM Fact(1) = 1 OBVIOUS\n"); ("RecursiveArity", "EXTENDS Naturals\nRECURSIVE Fact(_)\nFact(a, b) == Fact(a - 1)\nTHEOREM Fact(1, 2) = 1 BY DEF Fact\n");
    ("RecursiveUsed", "EXTENDS Naturals\nRECURSIVE Fact(_)\nFact(n) == IF n = 0 THEN 1 ELSE n * Fact(n - 1)\nTHEOREM Fact(1) = 1 BY DEF Fact\n");
    ("ArityFew", "EXTENDS Naturals\nF(a, b) == a + b\nTHEOREM F(1) = 1 BY DEF F\n"); ("ArityMany", "EXTENDS Naturals\nF(a) == a\nTHEOREM F(1, 2) = 1 BY DEF F\n"); ("ArityNone", "EXTENDS Naturals\nF(a) == a\nTHEOREM F = 1 BY DEF F\n");
    ("ArityConstant", "EXTENDS Naturals\nCONSTANTS F(_), c\nTHEOREM F(1, 2) = c(3) OBVIOUS\n"); ("ArityOperator", "EXTENDS Naturals\nF(G(_)) == G(1)\nH(a, b) == a\nTHEOREM F(H) = 1 BY DEF F, H\n"); ("ArityLambda", "EXTENDS Naturals\nF(G(_)) == G(1)\nTHEOREM F(LAMBDA a, b : a) = 1 BY DEF F\n");
    ("ArityInfix", "EXTENDS Naturals\na ++ b == a\nTHEOREM ++(1, 2, 3) = 1 BY DEF ++\n"); ("ArityBuiltin", "EXTENDS Naturals\nTHEOREM DOMAIN = 1 OBVIOUS\n");
    (* tuples of variables *)
    ("TupleUnbounded", "THEOREM \\E <<a, b>> : a = b OBVIOUS\n"); ("TupleChoose", "CONSTANT S\nTHEOREM (CHOOSE <<a, b>> \\in S \\X S : a = b) = 1 OBVIOUS\n"); ("TupleChooseUnbounded", "THEOREM (CHOOSE <<a, b>> : a = b) = 1 OBVIOUS\n");
    ("TupleSetOther", "CONSTANT S\nTHEOREM \\A <<a, b, c>> \\in S \\X S : a = b OBVIOUS\n"); ("TupleSet", "CONSTANT S\nTHEOREM {<<a, b>> \\in S : a = b} = {a : <<a, b>> \\in S} OBVIOUS\n");
    ("TupleFunction", "CONSTANT S\nTHEOREM [<<a, b>> \\in S \\X S |-> a] = [<<a, b>> \\in S, c \\in S |-> b] OBVIOUS\n"); ("TupleFunctionDef", "CONSTANT S\nf[<<a, b>> \\in S \\X S, c \\in S] == a\nTHEOREM f = f BY DEF f\n");
    ("TupleOne", "CONSTANT S\nTHEOREM \\A <<a>> \\in S : a = a OBVIOUS\n"); ("TupleNone", "CONSTANT S\nTHEOREM \\A <<>> \\in S : TRUE OBVIOUS\n"); ("TupleSame", "CONSTANT S\nTHEOREM \\A <<a, a>> \\in S : a = a OBVIOUS\n");
    ("FunctionUnbounded", "f[x] == x\nTHEOREM f = f BY DEF f\n"); ("FunctionUnboundedExpr", "THEOREM [x |-> 1] = [y : 1] OBVIOUS\n");
    (* actions *)
    action "EnabledDeclared" "" "ASSUME NEW ACTION A PROVE ENABLED A" "BY ExpandENABLED"; action "EnabledDeclaredArg" "" "ASSUME NEW ACTION A(_) PROVE ENABLED (A(x') /\\ x' = 1)" "BY ExpandENABLED";
    action "EnabledState" "" "ASSUME NEW STATE P(_) PROVE ENABLED (P(x') /\\ x' = 1)" "BY ExpandENABLED"; action "EnabledUnknown" "" "ASSUME NEW P(_) PROVE ENABLED (P(x') /\\ x' = 1)" "BY ExpandENABLED";
    action "EnabledConstant" "" "ENABLED (C(x') = 1)" "BY ExpandENABLED"; action "EnabledCdot" "A == x' = x\nB == y' = y" "ENABLED (A \\cdot B)" "BY ExpandENABLED DEF A, B"; action "EnabledCdotBoth" "A == x' = x\nB == y' = y" "ENABLED (A \\cdot B)" "BY ExpandENABLED, ExpandCdot DEF A, B";
    action "CdotEnabled" "A == x' = x" "(A /\\ ENABLED A) \\cdot A" "BY ExpandCdot DEF A"; action "CdotDeclared" "" "ASSUME NEW ACTION A PROVE A \\cdot (x' = 1)" "BY ExpandCdot"; action "CdotPlain" "" "(x' = 1) \\cdot (x' = 2 /\\ y' = x)" "BY ExpandCdot";
    action "EnabledNested" "" "ENABLED (x' = 1 /\\ ENABLED (y' = 2))" "BY ExpandENABLED"; action "EnabledUnchanged" "" "ENABLED [x' = 1]_x /\\ ENABLED <<x' = 1>>_<<x, y>> /\\ ENABLED UNCHANGED <<x, y>>" "BY ExpandENABLED"; action "EnabledNone" "" "x = 1" "BY ExpandENABLED";
    action "EnabledAxiomsFail" "" "ENABLED (x' = 1)" "BY ENABLEDaxioms"; action "EnabledAxiomsPlain" "" "x = 1" "BY ENABLEDaxioms"; action "EnabledAxiomsMono" "A == x' = 1\nB == x' \\in {1}" "ASSUME A => B PROVE ENABLED A => ENABLED B" "BY ENABLEDaxioms";
    action "EnabledAxiomsEquiv" "A == x' = 1\nB == x' \\in {1}" "ASSUME A <=> B PROVE ENABLED A <=> ENABLED B" "BY ENABLEDaxioms"; action "EnabledRewritesFail" "" "x = 1" "BY ENABLEDrewrites"; action "EnabledRewrites" "A == x' = 1\nB == y' = 1" "ENABLED (A /\\ B) = (ENABLED A /\\ ENABLED B)" "BY ENABLEDrewrites";
    action "EnabledRewritesOr" "A == x' = 1\nB == x' = 2" "ENABLED (A \\/ B) = (ENABLED A \\/ ENABLED B)" "BY ENABLEDrewrites"; action "EnabledRewritesQuant" "" "ENABLED (\\E n \\in Nat : x' = n) = \\E n \\in Nat : ENABLED (x' = n)" "BY ENABLEDrewrites"; action "EnabledRulesFail" "" "x = 1" "BY ENABLEDrules";
    action "LevelFail" "" "x = 1" "BY LevelComparison"; action "LevelMore" "" "ASSUME NEW A, NEW B, NEW VARIABLE z, A = z PROVE B = z" "BY LevelComparison"; action "LambdifyPlain" "A == x' = 1" "ENABLED A" "BY Lambdify DEF A"; action "AutoUsePlain" "A == x' = 1" "ENABLED A => x' = 2" "BY AutoUSE";
    action "PrimeTwice" "A == x'" "A' = 1" "BY DEF A"; action "PrimeTwicePlain" "" "x'' = 1" "OBVIOUS"; action "PrimeEnabled" "" "(ENABLED (x' = 1))' = TRUE" "OBVIOUS"; action "PrimeConstant" "" "ASSUME NEW STATE P(_) PROVE P(k)' = P(k')" "OBVIOUS";
    action "PrimeOperator" "F(a) == a + x" "F(y)' = F(y')" "BY DEF F"; action "PrimeQuant" "" "(\\A n \\in {x} : n = y)' = (\\A n \\in {x'} : n = y')" "OBVIOUS"; action "TemporalZenon" "" "[](x = 1) => <>(x = 1)" "BY Zenon"; action "TemporalIsabelle" "" "[](x = 1) => <>(x = 1)" "BY Isa";
    action "TemporalLeads" "" "((x = 1) ~> (x = 2)) => ((x = 1) -+-> (y = 1))" "BY Zenon, Isa, SMT"; action "TemporalFair" "" "WF_x(x' = 1) => SF_<<x, y>>(x' = 1)" "BY Zenon"; action "TemporalLs4" "" "[](x = 1) => <>(x = 1)" "BY PTL"; action "TemporalLs4Action" "" "[][x' = 1]_x => []<>(x = 1 /\\ x' = 1)" "BY PTL";
    action "TemporalQuant" "" "\\EE z : [](z = x) \\/ \\AA u : <>(u = x)" "BY PTL"; action "TemporalMix" "" "ASSUME NEW TEMPORAL T, []T PROVE T /\\ T~>T" "BY PTL"; action "FairNoAction" "" "WF_x" "OBVIOUS"; action "FairStrongNoAction" "" "SF_x /\\ TRUE" "OBVIOUS"; action "FairReference" "A == INSTANCE MsgParts WITH d <- 1, v <- x" "WF_x!1" "OBVIOUS";
    action "FairStrongReference" "" "SF_x!1" "OBVIOUS"; action "FairReferenceArg" "A == INSTANCE MsgParts WITH d <- 1, v <- x" "WF_A!v(x' = 1)" "OBVIOUS"; action "BoxNoIndex" "" "[x' = 1]" "OBVIOUS"; action "DiamondNoIndex" "" "<<x' = 1>>_" "OBVIOUS"; action "AssumeTemporal" "ASSUME [](x = 1)" "TRUE" "OBVIOUS"; action "ConstantVariable" "CONSTANT x\nVARIABLE k" "x = k" "OBVIOUS";
    (* names of parts of definitions *)
    ("RefColonDeep", "F(a) == /\\ a = 1\n        /\\ a = 2\nTHEOREM F(1)!1!: OBVIOUS\n"); ("RefArgsDeep", "F(a) == \\A x, y \\in {a} : x = y\nTHEOREM F(1)!(3, 4)!1!1!1 OBVIOUS\n"); ("RefArgsFew", "F(a) == \\A x, y \\in {a} : x = y\nTHEOREM F(1)!(3) OBVIOUS\n");
    ("RefEmptyLeft", "E == {}\nTHEOREM E!<< = 1 OBVIOUS\n"); ("RefOneRight", "E == {1}\nTHEOREM E!>> = 1 OBVIOUS\n"); ("RefArrows", "E == 1 = 2\nTHEOREM E!<< = E!>> OBVIOUS\n"); ("RefColonName", "G == 1 = 1\nTHEOREM G!:!foo OBVIOUS\n");
    ("RefFunction", "f == [x \\in {1} |-> x]\nTHEOREM f!(1) = 1 /\\ f!1 = {1} OBVIOUS\n"); ("RefIf", "E == IF 1 = 1 THEN 2 ELSE 3\nTHEOREM E!1 /\\ E!2 = 2 /\\ E!3 = 3 OBVIOUS\n"); ("RefIfMore", "E == IF 1 = 1 THEN 2 ELSE 3\nTHEOREM E!4 = 4 OBVIOUS\n");
    ("RefCase", "E == CASE 1 = 1 -> 2 [] OTHER -> 3\nTHEOREM E!1!1 /\\ E!2!1 = 3 OBVIOUS\n"); ("RefCaseLast", "E == CASE 1 = 1 -> 2 [] 1 = 2 -> 3\nTHEOREM E!3!1 OBVIOUS\n"); ("RefLet", "E == LET y == 1 IN y = 1\nTHEOREM E!1 OBVIOUS\n"); ("RefLetName", "E == LET y == 1 IN y = 1\nTHEOREM E!y = 1 OBVIOUS\n");
    ("RefRecord", "r == [a |-> 1, b |-> 2]\nTHEOREM r!1 = 1 OBVIOUS\n"); ("RefRecordName", "r == [a |-> 1, b |-> 2]\nTHEOREM r!a = 1 OBVIOUS\n"); ("RefChoose", "c == CHOOSE x \\in {1} : x = 1\nTHEOREM c!(1) /\\ c!1 = {1} OBVIOUS\n"); ("RefExcept", "CONSTANT f\ng == [f EXCEPT ![1] = 2]\nTHEOREM g!1 = f /\\ g!2 = 2 OBVIOUS\n");
    ("RefPrime", "VARIABLE v\nA == v' = v\nTHEOREM A!2 = v /\\ A!1!1 = v OBVIOUS\n"); ("RefBox", "VARIABLE v\nA == [][v' = v]_v\nTHEOREM A!1!2 = v OBVIOUS\n"); ("RefFair", "VARIABLE v\nA == WF_v(v' = v)\nTHEOREM A!1 = v /\\ A!2 OBVIOUS\n"); ("RefText", "s == \"abc\"\nTHEOREM s!1 = 1 OBVIOUS\n"); ("RefNumber", "n == 12\nTHEOREM n!1 = 1 OBVIOUS\n");
    ("RefTheorem", "THEOREM T == \\A x \\in {1} : x = 1 OBVIOUS\nTHEOREM T!(1) /\\ T!1 = {1} OBVIOUS\n"); ("RefAssume", "THEOREM T == ASSUME NEW x \\in {1}, x = 1 PROVE x = 2 OBVIOUS\nTHEOREM T!1 /\\ T!2 OBVIOUS\n"); ("RefAssumeMore", "THEOREM T == ASSUME 1 = 1 PROVE 2 = 2 OBVIOUS\nTHEOREM T!3 OBVIOUS\n");
    ("RefStep", "THEOREM T == 1 = 1\n<1>1. 1 = 1 OBVIOUS\n<1>2. QED BY <1>1!1, <1>1!:\n"); ("RefBinder", "F(G(_)) == G(1)\nTHEOREM F(LAMBDA x : x)!1 = 1 OBVIOUS\n"); ("RefLambda", "F(a) == a\nTHEOREM F!(1) = 1 OBVIOUS\n"); ("RefInstance", "I(d) == INSTANCE MsgOnly\nTHEOREM I(1)!Th!1 = 1 OBVIOUS\n");
    ("InstOnly", "I(d) == INSTANCE MsgOnly\nTHEOREM I(1)!Th BY I(1)!Th\n"); ("InstOnlyPlain", "INSTANCE MsgOnly WITH d <- 1\nTHEOREM Th BY Th\n"); ("InstOnlyMissing", "INSTANCE MsgOnly\nTHEOREM Th BY Th\n"); ("InstOnlyTwice", "I == INSTANCE MsgOnly WITH d <- 1, d <- 2\nTHEOREM I!Th BY I!Th\n"); ("InstOnlyArgs", "I(d) == INSTANCE MsgOnly\nTHEOREM I!Th BY I!Th\n");
    (* texts that are no TLA+ *)
    ("LexComment", "THEOREM TRUE (* never ends\nOBVIOUS\n"); ("LexCommentNested", "THEOREM TRUE (* a (* b *) c\nOBVIOUS\n"); ("LexText", "THEOREM \"never ends = 1\nOBVIOUS\n"); ("LexEscape", "A == \"a\\qb\\\"\\n\\t\"\nTHEOREM A = A OBVIOUS\n"); ("LexChar", "THEOREM a $ b ` c OBVIOUS\n"); ("LexUnicode", "THEOREM \xe2\x88\x80 x \xe2\x88\x88 S : x = x OBVIOUS\n");
    ("LexNumber", "EXTENDS Reals\nTHEOREM 1.5 = \\b101 /\\ \\hFf = \\o17 /\\ 007 = 7 /\\ 1.50 = 1.5 OBVIOUS\n"); ("LexNumberBad", "THEOREM \\b12 = \\o9 /\\ \\hxyz = 1.2.3 OBVIOUS\n"); ("LexNumberName", "THEOREM 1a = a1 /\\ 2_ = _2 OBVIOUS\n"); ("LexReserved", "CONSTANT CHOOSE, IF\nTHEOREM TRUE OBVIOUS\n"); ("LexBackslash", "THEOREM a \\foo b OBVIOUS\n");
    ("SyntaxEnd", "THEOREM \\A x \\in\n"); ("SyntaxAssoc", "THEOREM 1 = 2 = 3 OBVIOUS\n"); ("SyntaxPrecedence", "EXTENDS Integers\nTHEOREM 1 + 2 - 3 .. 4 = {} /\\ a => b => c OBVIOUS\n"); ("SyntaxIf", "THEOREM IF 1 THEN 2 OBVIOUS\n"); ("SyntaxCase", "THEOREM CASE 1 -> 2 [] OTHER -> 3 [] 4 -> 5 OBVIOUS\n"); ("SyntaxLet", "THEOREM LET IN 1 = 1 OBVIOUS\n");
    ("SyntaxBullets", "THEOREM /\\ 1 = 1\n       \\/ 2 = 2\n     /\\ 3 = 3\n  OBVIOUS\n"); ("SyntaxExcept", "THEOREM [f EXCEPT !.a[1].b = @ + 1, ![2] = 3] = f OBVIOUS\n"); ("SyntaxAt", "THEOREM @ = 1 OBVIOUS\n"); ("SyntaxAssume", "ASSUME A == B == C\nTHEOREM TRUE OBVIOUS\n"); ("SyntaxNothing", ""); ("SyntaxDefinition", "A = 1\nTHEOREM TRUE OBVIOUS\n"); ("SyntaxInfixAlone", "THEOREM + 1 OBVIOUS\n");
    ("RecordTwice", "THEOREM [a |-> 1, a |-> 2] = [a : {1}, a : {2}] OBVIOUS\n"); ("BoundTwice", "THEOREM \\A x, x : \\E x : x = x OBVIOUS\n"); ("ParameterTwice", "F(a, a) == a\nTHEOREM F(1, 2) = 2 BY DEF F\n"); ("LetTwice", "THEOREM (LET a == 1 a == 2 IN a) = 2 OBVIOUS\n"); ("NumberHuge", "EXTENDS Integers\nTHEOREM 123456789012345678901234567890 > 1 OBVIOUS\n"); ("NumberReference", "THEOREM 1!1 = 2 OBVIOUS\n");
  ]

(** Modules that others use, and modules that do not begin or end as they should. *)
let whole : (string * bool * string) list =
  [
    ("MsgOnly", false, "---- MODULE MsgOnly ----\nCONSTANT d\nTHEOREM Th == d = d OBVIOUS\n====\n");
    ("MsgParts", false, "---- MODULE MsgParts ----\nEXTENDS Naturals\nCONSTANT d\nVARIABLE v\nDouble == d + d\nNext == v' = v + d\nAXIOM Ax == d = d\nAXIOM d > 0\nTHEOREM Th == Double = 2 * d BY DEF Double\n====\n");
    ("MsgLoopA", true, "---- MODULE MsgLoopA ----\nLOCAL INSTANCE MsgLoopC\nTHEOREM TRUE OBVIOUS\n====\n"); ("MsgLoopB", true, "---- MODULE MsgLoopB ----\nEXTENDS MsgLoopC\nTHEOREM TRUE OBVIOUS\n====\n");
    ("MsgLoopC", false, "---- MODULE MsgLoopC ----\nCONSTANT cc\nTHEOREM cc = cc OBVIOUS\n====\n"); ("MsgBroken", true, "---- MODULE MsgBroken ----\nTHEOREM /\\ OBVIOUS\n====\n"); ("MsgOtherName", true, "---- MODULE Another ----\nTHEOREM TRUE OBVIOUS\n====\n");
    ("MsgNoEnd", true, "---- MODULE MsgNoEnd ----\nTHEOREM TRUE OBVIOUS\n"); ("MsgNoStart", true, "THEOREM TRUE OBVIOUS\n====\n"); ("MsgEmpty", true, ""); ("MsgSpace", true, "  \n\t\n"); ("MsgTwo", true, "---- MODULE MsgTwo ----\nTHEOREM TRUE OBVIOUS\n====\n---- MODULE MsgSecond ----\n====\n");
    ("MsgNoName", true, "---- MODULE ----\nTHEOREM TRUE OBVIOUS\n====\n"); ("MsgInner", true, "---- MODULE MsgInner ----\n---- MODULE MsgInnerA ----\nTHEOREM FALSE OBVIOUS\n---- MODULE MsgInnerB ----\nTHEOREM TRUE OBVIOUS\n====\n====\nI == INSTANCE MsgInnerA\n====\n"); ("MsgZero", true, "---- MODULE MsgZero ----\nTHEOREM \000 = 1 OBVIOUS\n====\n");
    ("MsgReturns", true, "---- MODULE MsgReturns ----\r\nTHEOREM TRUE\r\n  OBVIOUS\r\n====\r\n"); ("MsgTabs", true, "---- MODULE MsgTabs ----\nTHEOREM\t/\\\tTRUE\n\t/\\\tTRUE\n        /\\ TRUE\n\tOBVIOUS\n====\n"); ("MsgText", true, "Some text.\n---- MODULE MsgText ----\nTHEOREM TRUE OBVIOUS\n====\nMore text.\n");
  ]

let () =
  let dir = Sys.argv.(1) in
  let write name text = let f = Filename.concat dir (name ^ ".tla") in Out_channel.with_open_bin f (fun oc -> output_string oc text); f in
  List.iter (fun (name, text) -> print_endline (write name (Printf.sprintf "---- MODULE %s ----\n%s====\n" name text))) cases;
  List.iter (fun (name, listed, text) -> let f = write name text in if listed then print_endline f) whole
