(* Files and options: fingerprints that are old, damaged, or of another program, files that cannot be read, options that are
   wrong, variables of the environment. Each situation is a list of commands in a directory of its own. Compares what they
   print, how they end, and which files are there afterwards.

   situations [-w DIR] [-k] [-v] [-zenon | -server] REFERENCE PORT [NAME...]

   With -zenon the programs are zenon, with -server the language server, else tlapm. The variables of `prover.ml` have to be
   set. *)

let dir = ref "situations.out"
let keep = ref false
let verbose = ref false
let tool = ref "tlapm"
let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> ""
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)

let rec remove f =
  match Unix.lstat f with
  | { Unix.st_kind = Unix.S_DIR; _ } -> (try Unix.chmod f 0o755 with _ -> ()); Array.iter (fun x -> remove (Filename.concat f x)) (Sys.readdir f); Unix.rmdir f
  | _ -> Sys.remove f
  | exception Unix.Unix_error _ -> ()

type step =
  | File of string * string
  | Change of string * (string -> string)
  | Mode of string * int
  | Directory of string
  | Remove of string
  | Run of string list
  | With of (string * string) list * string list  (** variables, and options *)
  | Input of string * string list
  | Streams of string option * string * string * string list
      (** the input, or none if that is closed; where the output and the errors go: "" as usual, "full" to a full disk, "closed" *)

(* A file of fingerprints is a row of values: a number, a table, and what was added since. *)
let parts s = let rec go i = if i >= String.length s then [] else let n = Marshal.total_size (Bytes.unsafe_of_string s) i in String.sub s i n :: go (i + n) in go 0
let number n s = match parts s with _ :: l -> String.concat "" (Marshal.to_string (n : int) [] :: l) | [] -> s
let newer s =
  match parts s with
  | a :: b :: l -> let x : Obj.t = Marshal.from_string b 0 in String.concat "" (a :: Marshal.to_string (Obj.with_tag (Obj.tag x + 1) x) [] :: l)
  | _ -> s
let first n s = String.sub s 0 (min n (String.length s))
let but n s = first (max 0 (String.length s - n)) s
let added s = s ^ Marshal.to_string ("0123456789abcdef", ([] : int list)) []

let text =
  {|---- MODULE Fp ----
EXTENDS Integers, TLAPS
CONSTANT P
THEOREM One == P => P BY Zenon
THEOREM Two == 1 + 1 = 2 BY Z3
THEOREM Three == P BY Zenon
THEOREM Four == \A x \in Nat : x >= 0 BY SMT
THEOREM Five == P \/ ~P OBVIOUS
THEOREM Six == P => P
<1>1. P = P OBVIOUS
<1>2. P => P OMITTED
<1>3. P \/ TRUE
<1> QED BY <1>1, <1>2
====
|}

let easy = "---- MODULE Easy ----\nTHEOREM TRUE OBVIOUS\n====\n"
let fp = ".tlacache/Fp.tlaps/fingerprints"
let fps = [ File ("Fp.tla", text); Run [ "Fp.tla" ] ]
let again = [ Run [ "Fp.tla" ]; Run [ "--printfp"; fp ]; Run [ "Fp.tla" ] ]
let damage name f = name, fps @ [ Change (fp, f) ] @ again
let option name l = name, [ File ("Fp.tla", text); File ("Easy.tla", easy); Run l ]

let facts = "---- MODULE Facts ----\nEXTENDS TLAPS\nCONSTANT a\nA == a = 1\nTHEOREM ASSUME A PROVE a = 1 BY A DEF A\nTHEOREM T == ASSUME NEW b, b = a PROVE b = a\n<1>1. b = a OBVIOUS\n<1>2. QED BY <1>1, A DEF A\nTHEOREM U == A => A BY T, SMTT(5) DEF A\n====\n"
let with_facts name l = name, File ("Facts.tla", facts) :: List.map (fun l -> Run (l @ [ "Facts.tla" ])) l

let situations =
  [ with_facts "shorter time" (List.map (fun m -> [ "--method"; m ]) [ "zenon:10"; "zenon:5"; "zenon:20"; "zenon:5"; "smt:3"; "smt:9"; "blast:1"; "fail:1" ]);
    with_facts "facts in one line" (List.map (fun d -> [ "--debug"; d ]) [ "oneline"; "main"; "oneline,main"; "tempfiles"; "nothing"; "" ]) ]
  @
  [ "fingerprints, used again", fps @ again;
    "fingerprints, kept from another version", fps @ [ Run [ "--safefp"; "Fp.tla" ]; Run [ "--cleanfp"; "Fp.tla" ]; Run [ "--printfp"; fp ] ];
    "fingerprints, printed names", fps @ [ Run [ "--fpp"; "Fp.tla" ]; Run [ "--nofp"; "Fp.tla" ]; Run [ "--nofpl"; "4"; "6"; "Fp.tla" ]; Run [ "--nofpl"; "6"; "5"; "Fp.tla" ] ];
    "fingerprints, erased", fps @ [ Run [ "--erasefp"; fp; "zenon" ]; Run [ "--printfp"; fp ]; Run [ "--erasefp"; fp; "cooper" ]; Run [ "--erasefp"; fp; "isabelle" ]; Run [ "Fp.tla" ] ];
    "fingerprints, erased wrongly", fps @ [ Run [ "--erasefp"; fp; "z3" ]; Run [ "--erasefp"; "nothing"; "zenon" ]; Run [ "--erasefp"; fp ]; Run [ "--erasefp"; "nothing"; "z3" ] ];
    "fingerprints, from another file", fps @ [ Change (fp, Fun.id); Run [ "--usefp"; fp; "Fp.tla" ]; Run [ "--usefp"; "nothing"; "Fp.tla" ]; Run [ "--usefp"; "Fp.tla"; "Fp.tla" ]; Run [ "--printfp"; "nothing" ]; Run [ "--printfp"; "Fp.tla" ] ];
    "fingerprints, of a file that changed", fps @ [ Change ("Fp.tla", fun s -> Str.global_replace (Str.regexp_string "P => P") "P => P /\\ P" s) ] @ again;
    damage "fingerprints, empty" (fun _ -> "");
    damage "fingerprints, 3 bytes" (first 3);
    damage "fingerprints, 25 bytes" (first 25);
    damage "fingerprints, 26 bytes" (first 26);
    damage "fingerprints, 60 bytes" (first 60);
    damage "fingerprints, 200 bytes" (first 200);
    damage "fingerprints, without the last byte" (but 1);
    damage "fingerprints, without the last 50 bytes" (but 50);
    damage "fingerprints, a text" (fun _ -> "This is not a file of fingerprints, although it is longer than a header.");
    damage "fingerprints, other number" (number 5);
    damage "fingerprints, old number" (number 20101013);
    damage "fingerprints, last number" (number 20210223);
    damage "fingerprints, newer" newer;
    (* tlapm takes the pair that was added for a text, so what it would print is an address. *)
    ("fingerprints, with one more", fps @ [ Change (fp, added); Run [ "Fp.tla" ] ]);
    damage "fingerprints, with a part of one more" (fun s -> but 3 (added s));
    damage "fingerprints, with a text behind them" (fun s -> s ^ "and more, which is not a value at all, but a text");
    ("fingerprints, damaged twice", fps @ [ Change (fp, first 60); Run [ "Fp.tla" ]; Change (fp, number 20210223); Run [ "Fp.tla" ]; Run [ "--printfp"; fp ] ]);
    ("fingerprints, unreadable", fps @ [ Mode (fp, 0); Run [ "Fp.tla" ]; Run [ "--printfp"; fp ]; Mode (fp, 0o444); Run [ "Fp.tla" ] ]);
    ("fingerprints, a directory", fps @ [ Remove fp; Directory fp; Run [ "Fp.tla" ]; Run [ "--printfp"; fp ] ]);
    ("cache, a file", [ File ("Fp.tla", text); File (".tlacache", "x"); Run [ "Fp.tla" ] ]);
    ("cache, not writable", [ File ("Fp.tla", text); Directory "c"; Mode ("c", 0o555); Run [ "--cache-dir"; "c"; "Fp.tla" ]; Run [ "--cache-dir"; "c/d"; "Fp.tla" ]; Run [ "--cache-dir"; "no/such/place"; "Fp.tla" ]; Mode ("c", 0o755) ]);
    ("cache, by a variable", [ File ("Fp.tla", text); With ([ "TLAPM_CACHE_DIR", "other" ], [ "Fp.tla" ]); With ([ "TLAPM_CACHE_DIR", "other" ], [ "--cache-dir"; "third"; "Fp.tla" ]); With ([ "TLAPM_CACHE_DIR", "" ], [ "Fp.tla" ]) ]);
    ("modules saved, by a variable", [ File ("Fp.tla", text) ] @ List.map (fun v -> With ([ "TLAPM_CACHE", v ], [ "--nofp"; "Fp.tla" ])) [ "gen"; "use"; "no"; "" ]);
    ("flattened, by a variable", [ File ("Fp.tla", text) ] @ List.map (fun v -> With ([ "TLAPM_FLATTEN", v ], [ "--nofp"; "--debug=tempfiles"; "Fp.tla" ])) [ "yes"; "true"; "no"; "" ]);
    ("normalized, by a variable", [ File ("Fp.tla", text) ] @ List.map (fun v -> With ([ "TLAPM_NORMALIZE", v ], [ "--nofp"; "--debug=tempfiles"; "Fp.tla" ])) [ "yes"; "true"; "no"; "" ]);
    ("solver, by a variable", [ File ("Fp.tla", text) ] @ List.map (fun v -> With ([ "TLAPM_SMT_SOLVER", v ], [ "--nofp"; "--method"; "smt"; "Fp.tla" ])) [ "z3 -smt2 \"$file\""; "cvc5 \"$file\""; "no_such_solver"; "" ]);
    ("no such file", [ File ("Fp.tla", text); Run [ "Nothing.tla" ]; Run [ "Nothing" ]; Run [ "Fp.tla"; "Nothing.tla" ]; Run [ "Nothing.tla"; "Fp.tla" ]; Run [ "a/b/Fp.tla" ]; Run [ "" ]; Run [ "." ] ]);
    ("file without its ending", [ File ("Fp.tla", text); File ("Other", text); Run [ "Fp" ]; Run [ "Other" ]; Run [ "./Fp.tla" ]; Run [ "../w/Fp.tla" ]; Run [ "Fp."; "Fp.tla.tla" ] ]);
    ("file that cannot be read", [ File ("Fp.tla", text); Mode ("Fp.tla", 0); Run [ "Fp.tla" ]; Mode ("Fp.tla", 0o644) ]);
    ("directory for a file", [ Directory "Fp.tla"; Run [ "Fp.tla" ] ]);
    ("two files", [ File ("Fp.tla", text); File ("Easy.tla", easy); Run [ "Fp.tla"; "Easy.tla" ]; Run [ "Easy.tla"; "Fp.tla" ]; Run [ "Easy.tla"; "Easy.tla" ] ]);
    ("other directories", [ Directory "a"; Directory "b"; File ("a/Easy.tla", easy); File ("b/Uses.tla", "---- MODULE Uses ----\nEXTENDS Easy\nTHEOREM TRUE OBVIOUS\n====\n"); Run [ "b/Uses.tla" ]; Run [ "-I"; "a"; "b/Uses.tla" ]; Run [ "-I"; "nothing"; "-I"; "a"; "b/Uses.tla" ]; Run [ "-I"; "+x"; "-I"; "a"; "b/Uses.tla" ]; Run [ "-I"; "" ; "b/Uses.tla" ] ]);
    ("standard modules", [ File ("Naturals.tla", "---- MODULE Naturals ----\nNat == {}\n====\n"); File ("Uses.tla", "---- MODULE Uses ----\nEXTENDS Naturals\nTHEOREM Nat = {} BY DEF Nat\n====\n"); Run [ "Uses.tla" ]; Run [ "--prefer-stdlib"; "Uses.tla" ] ]);
    ("standard input", [ File ("Fp.tla", text); Input (easy, [ "--stdin"; "Easy.tla" ]); Input ("", [ "--stdin"; "Easy.tla" ]); Input (text, [ "--stdin"; "Fp.tla" ]); Input (easy, [ "--stdin" ]); Input (easy, [ "--stdin"; "Easy.tla"; "Fp.tla" ]); Input (easy, [ "Easy.tla" ]); Input ("no module", [ "--stdin"; "Easy.tla" ]) ]);
    ("parser by a variable", [ File ("Easy.tla", easy); With ([ "TLAPM_PARSER_BACKEND", "foo" ], [ "Easy.tla" ]); With ([ "TLAPM_PARSER_BACKEND", "TLAPM" ], [ "Easy.tla" ]); With ([ "TLAPM_PARSER_BACKEND", "" ], [ "Easy.tla" ]); With ([ "TLAPM_PARSER_BACKEND", "Sany" ], [ "Easy.tla"; "Easy.tla" ]) ]);
    ("parser by an option", [ File ("Easy.tla", easy); Run [ "--parser"; "foo"; "Easy.tla" ]; Run [ "--parser"; "tlapm"; "Easy.tla" ]; Run [ "--parser"; "SANY"; "Easy.tla"; "Fp.tla" ]; Run [ "--parser"; "sany" ]; With ([ "PATH", "/nowhere" ], [ "--parser"; "sany"; "Easy.tla" ]) ]);
    ("nothing at all", [ Run []; Run [ "--nofp" ]; Run [ "--help" ]; Run [ "-help" ]; Run [ "--version" ]; Run [ "--where" ]; Run [ "--config" ]; Run [ "--version"; "--help" ] ]);
    ("no provers", [ File ("Fp.tla", text); With ([ "PATH", "/nowhere" ], [ "Fp.tla" ]); With ([ "PATH", "/nowhere" ], [ "--config"; "Fp.tla" ]) ]);
    option "one line" [ "--line"; "5"; "Fp.tla" ]; option "one line without anything" [ "--line"; "2"; "Fp.tla" ]; option "line 0" [ "--line"; "0"; "Fp.tla" ]; option "line far behind" [ "--line"; "1000"; "--strict"; "Fp.tla" ];
    option "some lines" [ "--toolbox"; "4"; "6"; "Fp.tla" ]; option "lines the wrong way" [ "--toolbox"; "6"; "4"; "--strict"; "Fp.tla" ]; option "strict" [ "--strict"; "Fp.tla" ]; option "strict, all proved" [ "--strict"; "Easy.tla" ];
    option "summary" [ "--summary"; "Fp.tla" ]; option "summary, strict" [ "--summary"; "--strict"; "Fp.tla" ]; option "no proving" [ "--noproving"; "Fp.tla" ]; option "no proving, strict" [ "--noproving"; "--strict"; "Fp.tla" ]; option "timing" [ "--timing"; "Easy.tla" ];
    option "method with a time" [ "--method"; "zenon:2.5,smt:1"; "Fp.tla" ]; option "method with a bad time" [ "--method"; "zenon:abc"; "Fp.tla" ]; option "method without a time" [ "--method"; "zenon:"; "Fp.tla" ]; option "method unknown" [ "--method"; "foo"; "Fp.tla" ];
    option "method unknown with a time" [ "--method"; "foo:3"; "Fp.tla" ]; option "no method" [ "--method"; ""; "Fp.tla" ]; option "methods" [ "--method"; "zenon,,smt"; "Fp.tla" ]; option "method fail" [ "--method"; "fail"; "Fp.tla" ]; option "method twice" [ "--method"; "fail"; "--method"; "zenon"; "Fp.tla" ];
    option "solver" [ "--solver"; "z3 \"$file\""; "Fp.tla" ]; option "solver without a file" [ "--solver"; "z3"; "Fp.tla" ]; option "solver unknown" [ "--solver"; "nothing \"$file\""; "Fp.tla" ]; option "logic" [ "--smt-logic"; "FOO"; "Fp.tla" ];
    option "threads" [ "--threads"; "-1"; "Fp.tla" ]; option "no threads" [ "--threads"; "0"; "Easy.tla" ]; option "threads, a word" [ "--threads"; "x"; "Fp.tla" ]; option "threads, nothing" [ "--threads" ]; option "stretch, a word" [ "--stretch"; "x"; "Fp.tla" ]; option "stretch 0" [ "--stretch"; "0"; "Fp.tla" ];
    option "stretch, less than 0" [ "--stretch"; "-1"; "Fp.tla" ]; option "stretch nan" [ "--stretch"; "nan"; "Fp.tla" ]; option "wait" [ "--wait"; "1"; "Fp.tla" ]; option "wait, less than 0" [ "--wait"; "-1"; "Easy.tla" ]; option "toolbox with one number" [ "--toolbox"; "4" ]; option "unknown option" [ "--foo"; "Fp.tla" ];
    option "unknown option behind the file" [ "Fp.tla"; "--foo" ]; option "options after two dashes" [ "--"; "--foo"; "Fp.tla" ]; option "option with a sign" [ "--threads=2"; "Fp.tla" ]; option "deprecated" [ "--fast-isabelle"; "--paranoid"; "--isaprove"; "--fpdir"; "x"; "Easy.tla" ]; option "verbose" [ "--verbose"; "Easy.tla" ];
    option "obligations" [ "--printallobs"; "Fp.tla" ]; option "not flat" [ "--noflatten"; "Fp.tla" ]; option "not normal" [ "--nonormal"; "Fp.tla" ]; option "no logic" [ "--suppress-all"; "Fp.tla" ]; option "toolbox version" [ "--toolbox-vsn"; "3"; "Fp.tla" ]; option "toolbox version 0" [ "--toolbox-vsn"; "0"; "Easy.tla" ];
    option "check without Isabelle" [ "-C"; "Fp.tla" ]; option "debug, old solver" [ "--debug"; "oldsmt"; "Fp.tla" ]; option "debug, nothing" [ "--debug"; ""; "Easy.tla" ]; option "debug, unknown" [ "--debug"; "foo,-bar"; "Easy.tla" ]; option "debug, a dash" [ "--debug"; "-"; "Easy.tla" ] ]
  @ List.map (fun f -> option ("debug " ^ f) [ "--debug"; f; "Fp.tla" ])
      [ "abs"; "alldefs"; "disable_arithmetic"; "garish"; "hidden"; "inst"; "ix"; "leafproofs"; "main"; "meth"; "noby"; "noprinting"; "no_smt_set_extensionality"; "oneline"; "proof"; "rep"; "rw"; "rwsetext"; "sany"; "simpl"; "simplify"; "smarter_types"; "tempfiles"; "temporal"; "trivial"; "verbose"; "oneline,garish"; "alldefs,-alldefs" ]

(* The same for zenon: its options, the errors in its languages, and what it cannot write. *)
let provable = {|$goal (=> (/\ p q) p)
|}
let znn name ?(options = [ "-ocoq" ]) text = name, [ File ("a.znn", text); Run (("-p0" :: options) @ [ "a.znn" ]) ]
let coz name ?(options = [ "-ocoq" ]) text = name, [ File ("a.coz", text); Run (("-p0" :: "-icoq" :: options) @ [ "a.coz" ]) ]
let tptp name ?(options = [ "-ocoq" ]) text = name, [ File ("a.p", text); Run (("-p0" :: "-itptp" :: options) @ [ "a.p" ]) ]
let with_options name l = znn name ~options:l provable
let outputs = [ "-ocoq"; "-ocoqterm"; "-oisar"; "-ol"; "-olx"; "-om"; "-onone" ]
let each name text = List.map (fun o -> znn (name ^ ", " ^ o) ~options:[ "-x"; "tla"; o ] text) outputs

let zenon =
  [ "nothing at all", [ Run []; Run [ "-help" ]; Run [ "--help" ]; Run [ "-v" ]; Run [ "-versions" ]; Run [ "-where" ]; Run [ "-foo" ]; Run [ "-x" ]; Run [ "-rnd" ] ];
    "files", [ File ("a.znn", provable); Directory "d"; Run [ "-p0"; "a.znn"; "a.znn" ]; Run [ "-p0"; "nothing.znn" ]; Run [ "-p0"; "d" ]; Mode ("a.znn", 0); Run [ "-p0"; "a.znn" ]; Mode ("a.znn", 0o644); Input (provable, [ "-p0"; "-ocoq"; "-" ]); Input ("", [ "-p0"; "-" ]); Input ("$goal (", [ "-p0"; "-" ]) ];
    with_options "time, a word" [ "-max-time"; "abc" ]; with_options "time, nothing" [ "-max-time"; "" ]; with_options "time, other unit" [ "-max-time"; "3x" ]; with_options "time, only a unit" [ "-max-time"; "s" ]; with_options "time in hours" [ "-max-time"; "0.5h" ]; with_options "time, less than 0" [ "-max-time"; "-1" ]; with_options "time nan" [ "-max-time"; "nand" ];
    with_options "size and time" [ "-max"; "100M/10s" ]; with_options "size without time" [ "-max"; "100M" ]; with_options "size and time, bad" [ "-max"; "100M/x" ]; with_options "size, time and more" [ "-max"; "1G/1k/10s" ]; with_options "small size" [ "-max-size"; "1k" ]; with_options "terabytes" [ "-max-size"; "2T"; "-max-step"; "1M" ]; with_options "no steps" [ "-max-step"; "0" ];
    with_options "extension unknown" [ "-x"; "foo" ]; with_options "extension twice" [ "-x"; "tla"; "-x"; "tla" ]; with_options "extension focal" [ "-x"; "focal" ]; with_options "extension induct" [ "-x"; "induct" ]; with_options "extension coqbool" [ "-x"; "coqbool" ]; with_options "extension equiv" [ "-x"; "equiv" ]; with_options "extension recfun" [ "-x"; "recfun" ]; with_options "all extensions" [ "-x"; "focal"; "-x"; "induct"; "-x"; "tla" ];
    with_options "numbers of the search" [ "-stats"; "-onone" ]; with_options "progress messages" [ "-p2" ]; with_options "random" [ "-rnd"; "x" ]; with_options "depth, a word" [ "-oh"; "x" ]; with_options "depth 0" [ "-oh"; "0" ]; with_options "depth, less than 0" [ "-oh"; "-3" ]; with_options "context" [ "-context"; "-loadpath"; "x"; "-ocoq" ]; with_options "context, term" [ "-context"; "-loadpath"; "x"; "-ocoqterm" ]; with_options "quiet" [ "-q"; "-ocoq" ];
    ("messages to a file", [ File ("a.znn", "$hyp \"h\" (p x)\n"); Run [ "-p0"; "-wout"; "messages"; "a.znn" ]; Run [ "-p0"; "-errmsg"; "HEAD"; "a.znn" ]; Run [ "-p0"; "-w"; "a.znn" ]; Run [ "-p0"; "-wout"; "no/such/place"; "a.znn" ]; Run [ "-p0"; "-errmsg"; "HEAD"; "-w"; "-wout"; "x"; "a.znn" ] ]);
    ("other language", [ File ("a.znn", provable); File ("a.p", "fof(a, conjecture, (p => p)).\n"); File ("a.coz", "Parameter p : Prop.\nTheorem t : p -> p.\n"); Run [ "-p0"; "-itptp"; "a.znn" ]; Run [ "-p0"; "-icoq"; "a.znn" ]; Run [ "-p0"; "a.p" ]; Run [ "-p0"; "-icoq"; "a.p" ]; Run [ "-p0"; "a.coz" ]; Run [ "-p0"; "-itptp"; "a.coz" ]; Run [ "-p0"; "-itptp"; "-ocoq"; "a.p" ]; Run [ "-p0"; "-ifocal"; "-ocoq"; "a.coz" ]; Run [ "-p0"; "-itptp"; "-iz"; "a.znn" ] ]);
    ("included files", [ File ("a.znn", "$include \"b.znn\"\n$include \"c.znn\"\n$goal (=> p r)\n"); File ("b.znn", "$hyp \"one\" (=> p q)\n"); Directory "d"; File ("d/c.znn", "$hyp \"two\" (=> q r)\n"); Run [ "-p0"; "a.znn" ]; Run [ "-p0"; "-I"; "d"; "-ocoq"; "a.znn" ]; Run [ "-p0"; "-I"; "d"; "-I-"; "a.znn" ]; File ("b.znn", "$hyp ("); Run [ "-p0"; "-I"; "d"; "a.znn" ] ]);
    ("included files of TPTP", [ File ("a.p", "include('b.p').\ninclude('c.p', [two, four]).\nfof(g, conjecture, (p => r)).\n"); File ("b.p", "fof(one, axiom, (p => q)).\n"); Directory "d"; File ("d/c.p", "fof(two, axiom, (q => r)).\nfof(three, axiom, $false).\n"); Run [ "-p0"; "-itptp"; "a.p" ]; Run [ "-p0"; "-itptp"; "-I"; "d"; "-ocoq"; "a.p" ]; File ("b.p", "fof(one, axiom, ("); Run [ "-p0"; "-itptp"; "-I"; "d"; "a.p" ] ]);
    znn "empty" ""; znn "only a comment" "; nothing\n# at all"; znn "no goal" "$hyp \"h\" p\n"; znn "goal that is false" "$goal F.\n"; znn "goal that is true" "$goal T.\n"; znn "two goals" "$goal p\n$goal (\\/ q (-. q))\n"; znn "no proof" "$goal p\n";
    znn "syntax, open" "$goal (=> p p"; znn "syntax, close" "$goal (=> p p))\n"; znn "syntax, nothing" "$goal\n"; znn "syntax, no name" "$hyp p\n"; znn "syntax, word" "goal p\n"; znn "syntax, connective alone" "$goal (/\\)\n"; znn "syntax, equality of one" "$goal (= a)\n"; znn "syntax, equality of three" "$goal (= a b c)\n"; znn "syntax, quantifier" "$goal (A. x (p x))\n";
    znn "characters, bad one" "$goal {p}\n"; znn "characters, 200" "$goal \200\n"; znn "characters, 0" "$goal \000 p\n"; znn "characters, bad escape" "$goal (p \"a\\qb\")\n"; znn "characters, end of a line in a text" "$goal (p \"a\nb\")\n"; znn "characters, text without an end" "$goal (p \"abc"; znn "characters, bad one in a text" "$goal (p \"\195\164\")\n"; znn "characters, escapes" "$goal (=> (p \"a\\n\\x41\\\"\") (p \"a\\n\\x41\\\"\"))\n"; znn "characters, returns" "$goal\r\n(=> p\rp)\r\n{";
    znn "number of a hypothesis" "$hyp $5 \"h\" p\n$hyp $99999999999999999999 \"h\" p\n$goal p\n"; znn "number of a hypothesis, large" "$hyp $4611686018427387903 \"h\" p\n$goal p\n";
    znn "definition" "$def \"d\" (f x y) (/\\ (p x) (p y))\n$goal (=> (f a b) (p a))\n"; znn "definition with too few" "$def \"d\" (f x y) (p x)\n$goal (=> (f a) (p a))\n"; znn "definition with too many" "$def \"d\" (f x) (p x)\n$goal (=> (f a b) (p a))\n"; znn "definition twice" "$def \"d\" (f x) (p x)\n$def \"e\" (f x) (q x)\n$goal (=> (f a) (p a))\n"; znn "definition of itself" "$def \"d\" (f x) (f x)\n$goal (f a)\n"; znn "definition, not used" "$def \"d\" (f x) (p x)\n$hyp \"h\" q\n$goal (=> r r)\n";
    znn "signature" ~options:[ "-ocoq"; "-context" ] "$sig p (\"nat\") \"Prop\"\n$goal (=> (p a) (p a))\n"; znn "signature in Isar" ~options:[ "-oisar"; "-context" ] "$sig p (\"nat\") \"Prop\"\n$goal (=> (p a) (p a))\n"; znn "inductive in Isar" ~options:[ "-oisar"; "-context" ] "$indset nat () ((O) (S $self))\n$goal (=> p p)\n"; znn "context in Isar" ~options:[ "-oisar"; "-context"; "-x"; "tla" ] "$def \"d\" (f x) (p x)\n$hyp \"h\" (f a)\n$goal (p a)\n";
    znn "induction" ~options:[ "-ocoq"; "-x"; "induct" ] "$indset nat () ((O) (S $self))\n$goal (A. ((n \"nat\") (\\/ (= n O) (E. ((m \"nat\") (= n (S m)))))))\n"; znn "induction, term" ~options:[ "-ocoqterm"; "-x"; "induct" ] "$indset nat () ((O) (S $self))\n$goal (-. (= O (S n)))\n"; znn "cases" ~options:[ "-ocoq"; "-x"; "induct" ] "$indset nat () ((O) (S $self))\n$goal (=> (p a) ($match n (O) (p a) (S m) (p a)))\n"; znn "no cases" ~options:[ "-ocoq"; "-x"; "induct" ] "$indset nat () ((O) (S $self))\n$goal ($match (O))\n";
    znn "recursion" ~options:[ "-ocoq"; "-x"; "recfun"; "-x"; "induct" ] "$indset nat () ((O) (S $self))\n$fixpoint \"d\" n (f n) ($match n (O) T. (S m) (f m))\n$goal (f O)\n"; znn "let" ~options:[ "-ocoq"; "-x"; "induct" ] "$goal ($let x a (=> (p x) (p a)))\n"; znn "fixpoint" ~options:[ "-ocoq"; "-x"; "induct" ] "$goal ($fix ((f x) (p x)) a)\n"; znn "choice" "$goal (=> (E. ((x) (p x))) (p (t. ((x) (p x)))))\n"; znn "function as a term" "$goal (=> (p ((x) x)) (p ((x) x)))\n"; znn "applied variable" "$goal (A. ((f) (=> (f a) (f a))))\n";
    znn "record with an odd number" ~options:[ "-x"; "tla"; "-oisar" ] "$goal (= (TLA.fapply (TLA.record \"a\" 1 \"b\") \"a\") 1)\n"; znn "record with a field twice" ~options:[ "-x"; "tla"; "-oisar" ] "$goal (= (TLA.fapply (TLA.record \"a\" 1 \"a\" 2) \"a\") 1)\n"; znn "record with a variable twice" ~options:[ "-x"; "tla"; "-oisar" ] "$goal (= (TLA.fapply (TLA.record x 1 x 2) \"a\") 1)\n"; znn "set of records with a field twice" ~options:[ "-x"; "tla"; "-oisar" ] "$hyp \"h\" (TLA.in r (TLA.recordset \"a\" S \"a\" T))\n$goal (TLA.in (TLA.fapply r \"a\") S)\n"; znn "set of records with an odd number" ~options:[ "-x"; "tla"; "-oisar" ] "$hyp \"h\" (TLA.in r (TLA.recordset \"a\" S \"b\"))\n$goal (TLA.in (TLA.fapply r \"a\") S)\n";
    coz "empty, Coq" ""; coz "syntax, Coq" "Theorem t : p ->.\n"; coz "characters, Coq" "Theorem t : p $ q.\n"; coz "comment without an end, Coq" "(* never\nTheorem t : p -> p.\n"; coz "comments in comments, Coq" "(* a (* b *) c *)\nTheorem t : p -> p.\n"; coz "text without an end, Coq" "Theorem t : p \"abc"; coz "name in brackets, Coq" "Theorem t : a.(b.c) -> a.(b.c).\n"; coz "name in open brackets, Coq" "Theorem t : a.(b.c -> p.\n"; coz "header, Coq" "%%begin-auto-proof\n%%location: x\n%%name: thm\nParameter p : Prop.\np -> p\n%%end-auto-proof\n"; coz "header without a name, Coq" "%%begin-auto-proof\n%%foo: x\np -> p\n%%end-auto-proof\n"; coz "header without an end, Coq" "%%begin-auto-proof\np -> p\n";
    coz "everything, Coq" "Definition d (x : nat) (y : nat) : Prop := x = y.\nParameter p : nat -> Prop.\n(*_MUST_USE_*) Parameter h : forall x : nat, p x.\nInductive list (A : Set) : Set := nil : list A | cons : A -> list A -> list A.\nTheorem t : (forall x y : nat, d x y -> x = y) /\\ (exists z : nat, p z) /\\ (if True then True else False) /\\ (p 3 <-> p 3) \\/ ~ (1 <> 2).\n"; coz "names that nobody uses, Coq" "Parameter h : p -> q.\nDefinition d := r.\n(*_MUST_USE_*) Parameter i : q.\nTheorem t : r -> r.\n"; coz "terms, Coq" ~options:[ "-ocoqterm"; "-x"; "focal" ] "Theorem t : let x := a in let (y : nat) := b in (fun z : nat => p z x y) c -> @p _ c a b.\n"; coz "matching, Coq" ~options:[ "-ocoq"; "-x"; "induct" ] "Inductive nat : Set := O : nat | S : nat -> nat.\nTheorem t : match S O with | O => False | S n => n = O end.\n";
    tptp "empty, TPTP" ""; tptp "syntax, TPTP" "fof(a, axiom, p => ).\n"; tptp "characters, TPTP" "fof(a, axiom, p ? q).\n"; tptp "bad escape, TPTP" "fof('a\\b', axiom, p).\n"; tptp "bad character in a name, TPTP" "fof('a\nb', axiom, p).\n"; tptp "bad escape in an object, TPTP" "fof(a, axiom, p(\"a\\b\")).\n"; tptp "bad character in an object, TPTP" "fof(a, axiom, p(\"a\n\")).\n"; tptp "names, TPTP" "fof('it''s', axiom, 'p q'(\"x\\\\y\", 1.5e3, -2/3)).\nfof(g, conjecture, 'p q'(\"x\\\\y\", 1.5e3, -2/3)).\n"; tptp "comment without an end, TPTP" "/* never\nfof(a, axiom, p).\n"; tptp "comments, TPTP" "% one\n/* two\n * three */ fof(g, conjecture, p | ~p). % four";
    tptp "role unknown, TPTP" "fof(a, foo, p).\nfof(g, conjecture, p).\n"; tptp "roles, TPTP" "fof(a, axiom, p).\nfof(b, hypothesis, q).\nfof(c, definition, r).\nfof(d, lemma, s).\nfof(e, plain, t).\nfof(f, theorem, u).\ncnf(h, negated_conjecture, ~p | ~q).\n"; tptp "two conjectures, TPTP" "fof(a, conjecture, p | ~p).\nfof(b, conjecture, q | ~q).\n"; tptp "no such file, TPTP" "include('nothing.p').\nfof(g, conjecture, p).\n"; tptp "arity, TPTP" "fof(a, axiom, p(X, Y) & p(X)).\nfof(g, conjecture, p(a)).\n"; tptp "annotations, TPTP" "%@ foo\n%@coq bar\nfof(g, conjecture, p => p).\n" ]
  @ each "all kinds of formulas" "$hyp \"h1\" (A. ((x) (=> (p x) (q x))))\n$hyp \"h2\" (E. ((x) (p x)))\n$hyp \"h3\" (<=> r (-. s))\n$hyp \"h4\" (= a b)\n$goal (/\\ (E. ((x) (q x))) (\\/ r s) (= b a) (<= T. F.))\n"
  @ each "sets and functions" "$hyp \"h1\" (TLA.in x (TLA.cup A B))\n$hyp \"h2\" (TLA.subseteq A C)\n$hyp \"h3\" (TLA.subseteq B C)\n$goal (/\\ (TLA.in x C) (= (TLA.fapply (TLA.Fcn C ((y) (TLA.set y))) x) (TLA.set x)) (TLA.in x (TLA.setminus C (TLA.set))) (-. (TLA.in x (TLA.cap C TLA.emptyset))))\n"

(* The same for the language server: outputs that are closed or full, exceptions that nobody catches, broken packets. *)
let server =
  let packet ?length s = Printf.sprintf "Content-Length: %s\r\n\r\n%s" (match length with Some n -> n | None -> string_of_int (String.length s)) s in
  let help = [ "--help=plain" ] and stdio = [ "--stdio" ] in
  let one name ?(input = Some "") ?(out = "") ?(err = "") options = name, [ Streams (input, out, err, options) ] in
  let gets name input = one name ~input:(Some input) stdio in
  [
    one "help, full" ~out:"full" help; one "help, closed" ~out:"closed" help; one "help, errors closed" ~err:"closed" help; one "help, both full" ~out:"full" ~err:"full" help;
    one "help, both closed" ~out:"closed" ~err:"closed" help; one "help for a pager, full" ~out:"full" [ "--help=groff" ]; one "help" help;
    one "unknown option" [ "--nothing" ]; one "unknown option, full" ~err:"full" [ "--nothing" ]; one "unknown option, closed" ~err:"closed" [ "--nothing" ];
    one "no option" []; one "no option, full" ~out:"full" []; one "two ways" [ "--stdio"; "--port"; "5000" ];
    one "port that is no number" [ "--port"; "x" ]; one "port of the system" [ "--port"; "1" ];
    one "nothing comes" stdio; one "input closed" ~input:None stdio; one "nothing comes, full" ~out:"full" stdio; one "nothing comes, closed" ~out:"closed" stdio;
    one "nothing comes, errors full" ~err:"full" stdio; one "nothing comes, errors closed" ~err:"closed" stdio;
    one "log that cannot be written" [ "--stdio"; "--log-to=/nonexistent/x" ]; one "log is a directory" [ "--stdio"; "--log-to=/tmp" ];
    one "log is full" [ "--stdio"; "--log-to=/dev/full" ]; one "log without a name" [ "--stdio"; "--log-to=" ];
    ("variables", [ With ([ "DUNE_DIR_LOCATIONS", "a" ], help); With ([ "DUNE_DIR_LOCATIONS", "a:b:c" ], help); With ([ "DUNE_DIR_LOCATIONS", "tlapm:lib:/nonexistent" ], help) ]);
    gets "no header" "Hello\r\n\r\n"; gets "no length" "\r\n\r\n"; gets "header without end" "Content-Length: 5"; gets "other header" "X: 1\r\nContent-Length: 2\r\n\r\n{}";
    gets "length below zero" (packet ~length:"-5" "abc"); gets "length is too large" (packet ~length:"99999999999" "abc"); gets "length is no number" (packet ~length:"many" "abc");
    gets "length of 5000000000000000000" (packet ~length:"5000000000000000000" "abc"); gets "too short" (packet ~length:"10" "abc"); gets "too long" (packet ~length:"1" "{}");
    gets "no JSON" (packet "abc"); gets "a list" (packet "[]"); gets "a number" (packet "1"); gets "nothing in it" (packet "{}"); gets "empty" (packet "");
    gets "other version" (packet {|{"jsonrpc":"1.0","id":1,"method":"initialize","params":{}}|});
    gets "no parameters" (packet {|{"jsonrpc":"2.0","id":1,"method":"initialize"}|});
    gets "wrong parameters" (packet {|{"jsonrpc":"2.0","id":1,"method":"initialize","params":[1]}|});
    gets "parameters of the wrong type" (packet {|{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"capabilities":3}}|});
    gets "unknown request" (packet {|{"jsonrpc":"2.0","id":1,"method":"nothing"}|});
    gets "unknown notification" (packet {|{"jsonrpc":"2.0","method":"nothing"}|});
    gets "exit first" (packet {|{"jsonrpc":"2.0","method":"exit"}|});
    gets "answer to nothing" (packet {|{"jsonrpc":"2.0","id":7,"result":null}|});
    gets "zeros" (String.make 100 '\000'); gets "one long line" (String.make 3000000 'a'); gets "bytes that are no text" (packet "\"\xff\xfe\"");
  ]

(** All files, without those in directories with random names. *)
let rec tree base d =
  let full = Filename.concat base d in
  match (Unix.lstat full).Unix.st_kind with
  | Unix.S_DIR -> d :: List.concat_map (fun x -> tree base (Filename.concat d x)) (List.sort compare (Array.to_list (try Sys.readdir full with Sys_error _ -> [||])))
  | _ -> [ d ]
  | exception Unix.Unix_error _ -> []

let run program steps ~base =
  remove base;
  Sys.mkdir base 0o755;
  let file f = Filename.concat base f in
  Sys.mkdir (file "w") 0o755;
  let here f = Filename.concat (file "w") f in
  let b = Buffer.create 1000 in
  let command ?(closed = false) ?(out = "") ?(err = "") vars input options =
    (* One prover at a time, so that the order is always the same. *)
    let options = if List.mem "--threads" options || not (List.exists (String.ends_with ~suffix:".tla") options) then options else "--threads" :: "1" :: options in
    write (file "in") input;
    let both = Unix.openfile (file "out") [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC; Unix.O_APPEND ] 0o644 in
    let i = Unix.openfile (file "in") [ Unix.O_RDONLY ] 0 and full = Unix.openfile "/dev/full" [ Unix.O_WRONLY ] 0 in
    let attach kind fd = match kind with "closed" -> Unix.close fd | "full" -> Unix.dup2 full fd | _ -> Unix.dup2 both fd in
    let old = List.filter (fun v -> not (List.exists (fun (n, _) -> String.starts_with ~prefix:(n ^ "=") v) vars)) (Array.to_list (Unix.environment ())) in
    let env = Array.of_list (("STLA_CALLS=" ^ file "calls") :: (List.map (fun (n, v) -> n ^ "=" ^ v) vars @ old)) in
    let pid =
      match Unix.fork () with
      | 0 ->
          Sys.chdir (file "w");
          if closed then Unix.close Unix.stdin else Unix.dup2 i Unix.stdin;
          attach out Unix.stdout;
          attach err Unix.stderr;
          List.iter Unix.set_close_on_exec [ both; i; full ];
          (try Unix.execve program (Array.of_list (program :: options)) env with _ -> Unix._exit 126)
      | pid -> pid
    in
    List.iter Unix.close [ i; both; full ];
    let start = Unix.gettimeofday () in
    let rec wait () =
      match Unix.waitpid [ Unix.WNOHANG ] pid with
      | 0, _ when Unix.gettimeofday () -. start > (if !tool = "tlapm_lsp" then 5. else 90.) -> Unix.kill pid Sys.sigkill; ignore (Unix.waitpid [] pid); "did not end"
      | 0, _ -> Unix.sleepf 0.005; wait ()
      | _, Unix.WEXITED n -> Printf.sprintf "exit %d" n
      | _, Unix.WSIGNALED n -> Printf.sprintf "signal %d" n
      | _, Unix.WSTOPPED _ -> "stopped"
    in
    let how = wait () in
    Printf.bprintf b "$ %s %s\n%s%s\n" !tool (String.concat " " options) (read (file "out")) how
  in
  List.iter
    (function
      | File (f, s) -> write (here f) s
      | Change (f, g) -> let s = read (here f) in write (here f) (try g s with e -> "cannot change it: " ^ Printexc.to_string e)
      | Mode (f, m) -> (try Unix.chmod (here f) m with Unix.Unix_error _ -> Printf.bprintf b "no %s\n" f)
      | Directory d -> (try Unix.mkdir (here d) 0o755 with Unix.Unix_error _ -> Printf.bprintf b "no %s\n" d)
      | Remove f -> remove (here f)
      | Run l -> command [] "" l
      | With (v, l) -> command v "" l
      | Input (s, l) -> command [] s l
      | Streams (s, out, err, l) -> command ~closed:(s = None) ~out ~err [] (Option.value ~default:"" s) l)
    steps;
  Buffer.contents b, tree base "w"

(** Times are not the same twice; neither are random names, and backtraces, which the port does not have. *)
let plain program s =
  let r p by s = Str.global_replace (Str.regexp p) by s in
  s
  |> Str.global_replace (Str.regexp_string program) "PROGRAM"
  |> Str.global_replace (Str.regexp_string (Filename.dirname (Filename.dirname program))) "HOME"
  (* Where zenon's library is, as each program was built. *)
  |> r "\\((default \\|LoadPath \"\\|^\\)[^ \"]*/lib\\(/zenon\\)?\\([)\"]\\|$\\)" "\\1LIBRARY\\3"
  |> Str.global_replace (Str.regexp_string (Filename.concat !dir "")) "DIR/"
  |> r "DIR/[0-9]+\\.\\(ref\\|prt\\)" "DIR/X"
  |> r "time-used: [0-9.]+ ([0-9]+%)" "time-used: T"
  |> r "launched at [-0-9]+ [0-9:]+" "launched at T"
  |> r "[0-9][0-9][0-9][0-9]-[0-9]+-[0-9]+[T_ at]*[0-9]+[:_][0-9]+[:_][0-9]+" "DATE"
  |> r "\\(parsing\\|analysis\\|loading\\|generation\\|preparation\\|scheduling\\|checking\\|proving\\|other\\|total\\|[a-z]+\\) | [0-9.]+ *" "\\1 | T"
  |> r "[0-9]+\\.[0-9]+ *s\\b" "T"
  |> r "[0-9]+:[0-9]+:[0-9.]+" "T"
  |> r "tlapm_[0-9a-f]+" "tlapm_X"
  |> r "^ *\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) .*\n" ""
  |> (if !tool = "tlapm_lsp" then r "^ *\n" "" else Fun.id)

let lines s = String.split_on_char '\n' s

(** The files, each name once: those of earlier fingerprints are called after the second in which they were made. *)
let whole program (s, files) = plain program s ^ String.concat "\n" (List.sort_uniq compare (List.map (plain program) files)) ^ "\n"

let () =
  let rec options = function "-w" :: d :: l -> dir := d; options l | "-k" :: l -> keep := true; options l | "-v" :: l -> verbose := true; options l | "-zenon" :: l -> tool := "zenon"; options l | "-server" :: l -> tool := "tlapm_lsp"; options l | l -> l in
  match options (List.tl (Array.to_list Sys.argv)) with
  | reference :: port :: only ->
      if Filename.is_relative !dir then dir := Filename.concat (Sys.getcwd ()) !dir;
      List.iter (fun p -> if Filename.is_relative p || not (Sys.file_exists p) then failwith ("no program with a full path: " ^ p)) [ reference; port ];
      Sys.set_signal Sys.sighup Sys.Signal_default;
      if not (Sys.file_exists !dir) then Sys.mkdir !dir 0o755;
      let same = ref 0 and commands = ref 0 in
      let l = List.mapi (fun i s -> i, s) (match !tool with "zenon" -> zenon | "tlapm_lsp" -> server | _ -> situations) in
      let l = if only = [] then l else List.filter (fun (_, (n, _)) -> List.mem n only) l in
      List.iter
        (fun (i, (name, steps)) ->
          let go side program = whole program (run program steps ~base:(Filename.concat !dir (Printf.sprintf "%d.%s" i side))) in
          let a = go "ref" reference in
          let b = go "prt" port in
          commands := !commands + List.length (List.filter (function Run _ | With _ | Input _ | Streams _ -> true | _ -> false) steps);
          if a = b then incr same else Printf.printf "DIFFERS %s\n%!" name;
          if !verbose then print_string a;
          if a <> b then begin
            let rec go n = function
              | x :: l, y :: m when x = y -> go (n + 1) (l, m)
              | x :: _, y :: _ -> Printf.printf "  line %d: %s\n        : %s\n%!" n x y
              | x :: _, [] -> Printf.printf "  line %d: %s\n        : (end)\n%!" n x
              | [], y :: _ -> Printf.printf "  line %d: (end)\n        : %s\n%!" n y
              | [], [] -> ()
            in
            go 1 (lines a, lines b)
          end)
        l;
      Printf.printf "%d situations with %d commands, %d the same\n" (List.length l) !commands !same;
      if not !keep then remove !dir;
      exit (if !same = List.length l then 0 else 1)
  | _ -> prerr_endline "situations [-w DIR] [-k] [-v] [-zenon | -server] REFERENCE PORT [NAME...]"; exit 2
