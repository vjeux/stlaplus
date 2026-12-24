(*  Title:      files.ML

Writes the program: one file for each file of the source, and the tables that all of them use.
*)

structure Files =
struct

open Core Program;

(* closures: which function with how many arguments, and their numbers *)

type entry = {code: code, inst: inst option, given: int};

val base_codes = 2147483648;

fun rest_shape c k = map par_size (drop k (code_pars c));

(*Functions that are used as values, for each functor those of its body in a fixed order.*)
fun note_closures codes =
  let
    fun use c k =
      let
        val n = length (code_pars c);
        val ks = k upto n - 1;
      in
        Unsynchronized.change Gen.closure_uses (Inttab.map_default (code_id c, []) (fold (insert (op =)) ks));
        (case code_owner c of
          SOME f => Unsynchronized.change Gen.fctor_closures (Inttab.map_default (fctor_id f, []) (fn l =>
            l @ filter_out (member (op =) l) (map (pair (code_id c)) ks)))
        | NONE => ())
      end;
    fun go e () =
      (case e of
        XFun (c, _, k, es) => (use c k; fold go es ())
      | XIs (e, c, _, k) => (use c k; go e ())
      | XApp (f, es) => (Gen.note_ap (Gen.call_shape es); fold go (f :: es) ())
      | _ => fold_cx go e ());
  in
    List.app (fn c => go (code_body c) ()) codes;
    (*arguments of functors that are used as values*)
    Symtab.fold (fn (_, {code, given, ...}) => fn () => use code given) (! closures) ()
  end;

val by_id = Unsynchronized.ref (Inttab.empty: code Inttab.table);
fun code_of id = the (Inttab.lookup (! by_id) id);


(* functors inside of functors: their numbers follow those of the outer one *)

fun markers_of (Fctor {markers, ...}) = rev (! markers);
fun own_closures f = Inttab.lookup_list (! Gen.fctor_closures) (fctor_id f);
fun own_slots (Fctor {slots, ...}) = ! slots;

fun total_slots f = own_slots f + Integer.sum (map (total_slots o marker_fctor) (markers_of f));
fun total_closures f = length (own_closures f) + Integer.sum (map (total_closures o marker_fctor) (markers_of f));

fun offset total own f m =
  let
    fun go n [] = raise Fail "offset"
      | go n (m' :: ms) = if marker_id m = marker_id m' then n else go (n + total (marker_fctor m')) ms;
  in go (own f) (markers_of f) end;
fun slot_offset f m = offset total_slots own_slots f m;
fun closure_offset f m = offset total_closures (length o own_closures) f m;

(*All closures of an instance, those of the functors inside of it too.*)
fun instance_entries inst =
  (case inst of
    IM (m, _) =>
      let val f = marker_fctor m in
        map (fn (id, k) => {code = code_of id, inst = SOME inst, given = k}: entry) (own_closures f) @
        maps (fn m' => instance_entries (IM (m', SOME inst))) (markers_of f)
      end
  | IK => []);


(* numbers *)

fun entry_key ({code, inst, given}: entry) = code_key code inst ^ "/" ^ string_of_int given;

val words = Unsynchronized.ref (Symtab.empty: int Symtab.table);         (*entry: code word*)
val shape_entries = Unsynchronized.ref (Symtab.empty: entry list Symtab.table);
val statics = Unsynchronized.ref (Symtab.empty: int Symtab.table);        (*entry without values: its number*)
val static_list = Unsynchronized.ref ([]: entry list);
val shape_ids = Unsynchronized.ref (Symtab.empty: int Symtab.table);

(*What is called most often as a value comes first in the tables: a list from measurements, one name in each line.*)
fun entry_text ({code, inst, given}: entry) = Gen.code_text code inst ^ " " ^ string_of_int given;
val often = Unsynchronized.ref (Symtab.empty: int Symtab.table);
fun read_often file =
  often := (case try File.read (Path.explode file) of
    SOME s => Symtab.make_distinct (map_index (fn (i, l) => (l, i)) (split_lines (perhaps (try (unsuffix "\n")) s)))
  | NONE => Symtab.empty);

fun number_closures () =
  let
    val used = map #2 (Symtab.dest (! closures));
    val all =
      used |> maps (fn {code, inst, given} =>
        map (fn k => {code = code, inst = inst, given = k}: entry) (given upto length (code_pars code) - 1));
    val all' = sort_by (fn e: entry => code_name (#code e) ^ " " ^ entry_key e) (Symtab.fold (cons o #2) (Symtab.make_distinct (map (fn e => (entry_key e, e)) all) handle Symtab.DUP _ => fold (fn e => Symtab.update (entry_key e, e)) all Symtab.empty) []);
    val _ = List.app (fn e: entry => ignore (Gen.note_shape (rest_shape (#code e) (#given e)))) all';
    val _ = shape_ids := Symtab.make (map_index (fn (i, (s, _)) => (s, i)) (Symtab.dest (! Gen.shapes)));
    fun number (e: entry) =
      let
        val s = Gen.shape_text (rest_shape (#code e) (#given e));
        val es = Symtab.lookup_list (! shape_entries) s;
        val w = base_codes + the (Symtab.lookup (! shape_ids) s) * 1048576 + length es;
      in
        Unsynchronized.change shape_entries (Symtab.update (s, e :: es));
        Unsynchronized.change words (Symtab.update (entry_key e, w));
        if Gen.no_values (#code e) (#given e) then
          (Unsynchronized.change statics (Symtab.update (entry_key e, length (! static_list)));
            static_list := e :: ! static_list)
        else ()
      end;
    val (first, later) = List.partition (fn e => Symtab.defined (! often) (entry_text e)) all';
    val _ = List.app number (sort (int_ord o apply2 (fn e => the (Symtab.lookup (! often) (entry_text e)))) first @ later);
    val _ = shape_entries := Symtab.map (K rev) (! shape_entries);
    val _ = static_list := rev (! static_list);
  in
    (*for the list: names of the functions in the tables*)
    (case OS.Process.getEnv "SML_CLOSURES" of
      SOME file => File.write_list (Path.explode file) (maps (fn (s, es) => map_index (fn (i, e) => s ^ "_n" ^ string_of_int i ^ " " ^ entry_text e ^ "\n") es) (Symtab.dest (! shape_entries)))
    | NONE => ())
  end;


(* memory: values at the top level, closures without values, strings, places, large integers *)

val first_slot = Elab.first_slot;
val instance_base = Unsynchronized.ref (Inttab.empty: int Inttab.table);       (*by marker*)
val slots_end = Unsynchronized.ref 0;

fun place_instances ms =
  let
    fun place m n = (Unsynchronized.change instance_base (Inttab.update (marker_id m, n)); n + total_slots (marker_fctor m));
  in slots_end := fold place (filter (is_none o Whole.marker_owner) ms) (first_slot + ! Elab.global_slots) end;

fun hex n = "0x" ^ String.map Char.toLower (Int.fmt StringCvt.HEX n);
fun v_const n = "V { r: " ^ string_of_int n ^ " }";

fun static_address key = (case Symtab.lookup (! statics) key of SOME n => ! slots_end + 2 + 2 * n | NONE => ! slots_end);
fun word_of key = (case Symtab.lookup (! words) key of SOME w => hex w | NONE => "DEAD");

fun string_words s = 2 + (size s + 3) div 4;


(* comments of the source *)

fun source_comments text =
  let
    val n = size text;
    fun char i = if i < n then String.sub (text, i) else #"\000";
    fun string i = if i >= n then i else if char i = #"\\" then string (i + 2) else if char i = #"\"" then i + 1 else string (i + 1);
    (*the end of a comment that starts at i, with the number of lines in it*)
    fun comment i depth lines =
      if i >= n then (i, lines)
      else if char i = #"(" andalso char (i + 1) = #"*" then comment (i + 2) (depth + 1) lines
      else if char i = #"*" andalso char (i + 1) = #")" then if depth = 1 then (i + 2, lines) else comment (i + 2) (depth - 1) lines
      else comment (i + 1) depth (if char i = #"\n" then lines + 1 else lines);
    fun lines_in i j = let fun go k m = if k >= j then m else go (k + 1) (if char k = #"\n" then m + 1 else m) in go i 0 end;
    fun go i line acc =
      if i >= n then rev acc
      else if char i = #"\n" then go (i + 1) (line + 1) acc
      else if char i = #"\"" then let val j = string (i + 1) in go j (line + lines_in i j) acc end
      else if char i = #"(" andalso char (i + 1) = #"*" then
        let val (j, k) = comment i 0 0
        in go j (line + k) ((line, String.substring (text, i, j - i)) :: acc) end
      else go (i + 1) line acc;
  in go 0 1 [] end;

fun ascii s = String.translate (fn c => if Char.ord c < 128 then String.str c else "?") s;

fun comment_text s =
  let
    val inner = perhaps (try (unprefix "(*")) (perhaps (try (unsuffix "*)")) s);
    val ls = String.fields (fn c => c = #"\n") inner |> map (fn l => String.translate (fn #"\t" => "    " | #"\r" => "" | c => String.str c) l);
    fun drop_left l = Substring.string (Substring.dropl Char.isSpace (Substring.full l));
    fun indent l = if drop_left l = "" then NONE else SOME (size l - size (drop_left l));
    val rest = map_filter indent (if null ls then [] else tl ls);
    val m = if null rest then 0 else Integer.build (fn _ => fold Integer.min rest (hd rest));
    fun strip l = if size l >= m then String.extract (l, m, NONE) else "";
    fun trim l = Substring.string (Substring.dropr Char.isSpace (Substring.full l));
    val lines = (case ls of [] => [] | l :: ls => drop_left l :: map strip ls) |> map trim;
    fun drop_empty ("" :: ls) = drop_empty ls | drop_empty ls = ls;
  in map (fn "" => "//" | l => "// " ^ l) (rev (drop_empty (rev (drop_empty lines)))) end;


(* types *)

fun ty_text ty =
  let
    fun var n = "'" ^ (if n < 26 then String.str (Char.chr (97 + n)) else "a" ^ string_of_int n);
    val nums = Unsynchronized.ref ([]: int list);
    fun num n = (case find_index (fn m => m = n) (! nums) of ~1 => (nums := ! nums @ [n]; length (! nums) - 1) | i => i);
    fun paren b s = if b then "(" ^ s ^ ")" else s;
    (*1: argument of a type constructor, 2: part of a product, 3: argument of a function*)
    fun go p t =
      (case t of
        Dump.TVar (n, eq) => (if eq then "'" else "") ^ var (num n)
      | Dump.TCon (n, _, []) => n
      | Dump.TCon (n, _, [a]) => go 1 a ^ " " ^ n
      | Dump.TCon (n, _, ts) => "(" ^ commas (map (go 0) ts) ^ ") " ^ n
      | Dump.TFun (a, b) => paren (p >= 1) (go 3 a ^ " -> " ^ go 0 b)
      | Dump.TRec [] => "unit"
      | Dump.TRec fs =>
          if map #1 fs = map string_of_int (1 upto length fs) then paren (p = 1 orelse p = 2) (space_implode " * " (map (go 2 o #2) fs))
          else "{" ^ commas (map (fn (l, t) => l ^ ": " ^ go 0 t) fs) ^ "}"
      | Dump.TOver l => (case Dump.default_type l of "IntInf.int" => "int" | d => d)
      | Dump.TBad => "?");
  in go 0 ty end;


(* items *)

val is_reached = Unsynchronized.ref (Inttab.empty: Inttab.set);
fun reached_code c = Inttab.defined (! is_reached) (code_id c);
(*Itself, or another version of it.*)
fun is_written c = reached_code c orelse exists is_written (map_filter (fn v => v c) [Direct.longer_of, Waits.lazy_of] @ Special.copies_of c);

fun flush line = Blood.comment_lines 0 line;

fun closure_consts c =
  if is_some (code_owner c) then []
  else
    sort int_ord (Inttab.lookup_list (! Gen.closure_uses) (code_id c)) |> maps (fn k =>
      let val key = code_key c NONE ^ "/" ^ string_of_int k in
        ["pub const " ^ Gen.closure_name "c" c k ^ ": u32 = " ^ word_of key] @
        (if Gen.no_values c k then ["pub const " ^ Gen.closure_name "f" c k ^ ": V = " ^ v_const (static_address key)] else [])
      end);

fun function_lines c =
  (if not (reached_code c) then []
   else
    let
      val lines = Gen.function c;
      val doc = (case c of Code {ty = Dump.TBad, ...} => [] | Code {ty, ...} => ["/// " ^ ascii (ty_text ty)]);
    in closure_consts c @ doc @ lines @ [""] end) @
  (*the other versions of it*)
  maps function_lines (map_filter (fn v => v c) [Direct.longer_of, Waits.lazy_of] @ Special.copies_of c);

fun con_line (c: con) =
  if #nullary c then "pub const " ^ #name c ^ ": V = V { r: " ^ hex (base_codes + #num c) ^ " }"
  else "pub const " ^ #name c ^ ": u32 = " ^ string_of_int (#num c);

(*The source of a declaration that has no code.*)
fun source_lines (source: string list) (l: Dump.loc) =
  if #l1 l = 0 orelse null source then []
  else
    let
      val ls = take (#l2 l - #l1 l + 1) (drop (#l1 l - 1) source);
      fun trim l = Substring.string (Substring.dropr Char.isSpace (Substring.full l));
    in map (fn l => if trim l = "" then "//" else "// " ^ ascii (trim l)) ls end;

val printed = Unsynchronized.ref (Symtab.empty: Symtab.set);

fun slot_consts e =
  let
    fun go e acc = (case e of XSet (t, _, e) => go e (t :: acc) | _ => fold_cx go e acc);
    fun line t =
      (case (top_def t, top_owner t) of
        (Slot n, NONE) => "pub const " ^ top_name t ^ ": u32 = " ^ string_of_int (first_slot + n)
      | (Slot n, SOME _) => "pub const " ^ top_name t ^ ": u32 = " ^ string_of_int n
      | _ => raise Fail "slot_consts");
    (*the place of a printer can be set more than once*)
    val tops = rev (go e []) |> filter (fn t =>
      not (Symtab.defined (! printed) (top_name t)) andalso (Unsynchronized.change printed (Symtab.update (top_name t, ())); true));
  in map line tops end;

fun param_uses f =
  (*arguments of a functor that are called, and those that are used as values*)
  let
    val calls = Unsynchronized.ref (Symtab.empty: param Symtab.table);
    val values = Unsynchronized.ref (Symtab.empty: param Symtab.table);
    fun go e () =
      (case e of
        XArg (p as Param {fctor, path, ...}, es) =>
          (if fctor = fctor_id f then Unsynchronized.change calls (Symtab.update (path, p)) else ();
            fold go es ())
      | XParam (p as Param {fctor, path, ...}) => if fctor = fctor_id f then Unsynchronized.change values (Symtab.update (path, p)) else ()
      | XMatch (_, cs, _, _) =>
          (List.app (fn {pats, ...} => List.app (fn p => fold_pat_cx go p ()) pats) cs; fold_cx go e ())
      | _ => fold_cx go e ());
  in (go, fn () => (map #2 (Symtab.dest (! calls)), map #2 (Symtab.dest (! values)))) end;

val uses = Unsynchronized.ref (Inttab.empty: (param list * param list) Inttab.table);

(*Arguments of inner functors come from those of the outer ones.*)
fun find_uses ms codes =
  let
    fun outer m =
      (case Whole.marker_owner m of
        NONE => []
      | SOME _ =>
          let val (_, values) = the_default ([], []) (Inttab.lookup (! uses) (fctor_id (marker_fctor m)))
          in map (fn p => ent_cx (param_ent (Whole.marker_inst m) p)) values end);
    val fs = Inttab.build (fold (fn c => (case code_owner c of SOME f => Inttab.update (fctor_id f, f) | NONE => I)) codes);
  in
    Inttab.dest fs |> List.app (fn (id, f) =>
      let val (go, result) = param_uses f in
        List.app (fn c => (case code_owner c of SOME g => if eq_fctor (f, g) then go (code_body c) () else () | NONE => ())) codes;
        List.app (fn m => (case Whole.marker_owner m of SOME g => if eq_fctor (f, g) then List.app (fn e => go e ()) (outer m) else () | NONE => ())) ms;
        Unsynchronized.change uses (Inttab.update (id, result ()))
      end)
  end;

fun param_name (Param {name, ...}) = name;
fun param_names (Param {ty, ...}) =
  let val n = Integer.sum (map (fn t => if is_unit t then 0 else ty_size t) (#1 (strip_fun ty)))
  in take n ["a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k"] end;
(*Which instances of a functor use an argument.*)
val used_params = Unsynchronized.ref (Symtab.empty: inst list Symtab.table);

fun note_params () =
  used_params := Symtab.build (Symtab.fold (fn (_, (p, inst)) =>
    (case inst of
      IM (m, _) => Symtab.map_default (Whole.impl_key m p, []) (fn is => if exists (fn i => inst_key (SOME i) = inst_key (SOME inst)) is then is else is @ [inst])
    | IK => I)) (! params));
fun instances_with p m = Symtab.lookup_list (! used_params) (Whole.impl_key m p);

(*A number for each instance, also for those inside of other functors.*)
val all_markers = Unsynchronized.ref ([]: marker list);
val marker_index = Unsynchronized.ref (Inttab.empty: int Inttab.table);
fun note_markers ms =
  (all_markers := ms; marker_index := Inttab.make (map_index (fn (i, m) => (marker_id m, i + 1)) ms));
fun index_of m = the (Inttab.lookup (! marker_index) (marker_id m));
fun inst_number (IM (m, NONE)) = index_of m
  | inst_number (IM (m, SOME i)) = (inst_number i * 1024 + index_of m) mod 4294967296
  | inst_number IK = raise Fail "inst_number";

(*A trait only gives constants. The function of an instance is chosen by its number, which the compiler knows: Blood takes a
method of a trait for something that may write everywhere, and has no way to say that it uses the system.*)
fun choose_lines f head name p code default =
  let
    val arms = ! all_markers |> maps (fn m =>
      if fctor_id (marker_fctor m) <> fctor_id f then [] else
      map (fn i as IM (_, outer) =>
        (inst_number i, marker_name m ^ "." ^ name ^ (case outer of NONE => "" | SOME i' => "<" ^ Gen.type_text i' ^ ">") ^ code m) | IK => raise Fail "choose_lines")
      (instances_with p m)) |> sort (int_ord o apply2 #1);
    val _ = if has_duplicates (op =) (map #1 arms) then raise Fail ("instances of " ^ fctor_name f) else ();
  in
    ["@inline(always) pub fn " ^ fctor_name f ^ "." ^ name ^ "<K: " ^ fctor_name f ^ ".ARG>" ^ head ^ " {"] @
    (case arms of
      [(_, a)] => ["    " ^ a]
    | _ =>
        ["    match K.number() {"] @ map (fn (n, a) => "        " ^ string_of_int n ^ " => " ^ a) arms @
        ["        _ => { let _ = panic(\"no such instance\"); " ^ default ^ " }", "    }"]) @
    ["}"]
  end;

fun impl_code m p = #1 (the (Symtab.lookup (! Whole.impl_codes) (Whole.impl_key m p)));
fun arg_lines f (p as Param {name, ty, ...}) =
  let
    val r = rep_of (#2 (strip_fun ty));
    val names = param_names p;
  in
    choose_lines f
      ("(" ^ commas (map (fn n => n ^ ": V") names @ ["mut vm: VM"]) ^ ")" ^ (case r of RU => "" | r => " -> " ^ Gen.rep_text r) ^
        Gen.effects (Analysis.param_props p))
      ("arg_" ^ name) p
      (fn m => "(" ^ commas (names @ ["mut vm"]) ^ ")" ^ (if #fails (Analysis.code_props (impl_code m p)) then "?" else ""))
      (case r of RU => "()" | RB => "false" | RV => "unit")
  end;
fun value_lines f (p as Param {name, ...}) =
  choose_lines f "(mut vm: VM) -> V" ("val_" ^ name) p (K "(mut vm)") "unit";

fun functor_head f =
  let
    val name = fctor_name f;
    val (calls, values) = the_default ([], []) (Inttab.lookup (! uses) (fctor_id f));
  in
    ["pub trait " ^ name ^ ".ARG {",
     "    fn number() -> u32;",
     "    fn base() -> u32;",
     "    fn code(i: u32) -> u32;",
     "    fn fun_(i: u32) -> V;"] @
    (if Analysis.fctor_collects f then ["    /// Whether one of these functions may collect garbage.", "    fn collects() -> bool;"] else []) @
    ["}",
     "@inline(always) @overflow(wrap) pub fn " ^ name ^ ".at<K: " ^ name ^ ".ARG>(i: u32) -> u32 { K.base() + i }",
     "@inline(always) pub fn " ^ name ^ ".code<K: " ^ name ^ ".ARG>(i: u32) -> u32 { K.code(i) }",
     "@inline(always) pub fn " ^ name ^ ".fun_<K: " ^ name ^ ".ARG>(i: u32) -> V { K.fun_(i) }"] @
    maps (arg_lines f) calls @ maps (value_lines f) values @ [""]
  end;

fun indent_lines n ls = map (fn "" => "" | l => Blood.spaces n ^ l) ls;

fun marker_lines m =
  let
    fun is_used p = not (null (instances_with p m));
    val f = marker_fctor m;
    val owner = Whole.marker_owner m;
    val name = marker_name m;
    val (calls, values) = the_default ([], []) (Inttab.lookup (! uses) (fctor_id f));
    fun impl p =
      let val (Code {id, env, pars, ret, body, ty, loc, ...}, inner) = the (Symtab.lookup (! Whole.impl_codes) (Whole.impl_key m p));
      in
        maps function_lines inner @
        Gen.function (Code {id = id, name = name ^ ".arg_" ^ param_name p, owner = owner, env = env, pars = pars, ret = ret, body = body, ty = ty, loc = loc}) @ [""]
      end;
    fun value p =
      let val e = Lift.lift_code owner name Inttab.empty (ent_cx (param_ent (Whole.marker_inst m) p)) in
        Gen.function (Code {id = new_id (), name = name ^ ".val_" ^ param_name p, owner = owner, env = [], pars = [], ret = RV,
          body = Unsynchronized.ref e, ty = Dump.TBad, loc = no_loc}) @ [""]
      end;
    val collects =
      let
        val texts = calls |> filter is_used |> map (fn p =>
          let val c = #1 (the (Symtab.lookup (! Whole.impl_codes) (Whole.impl_key m p))) in
            if not (#gc (Analysis.code_props c)) then "false"
            else if is_some owner andalso Analysis.fctor_collects (the owner) andalso
              not (the_default false (Inttab.lookup (! Analysis.quiet_gc) (code_id c))) then "K.collects()"
            else "true"
          end);
      in
        if not (Analysis.fctor_collects f) then []
        else ["fn collects() -> bool { " ^ (if member (op =) texts "true" then "true" else if member (op =) texts "K.collects()" then "K.collects()" else "false") ^ " }"]
      end;
    val head =
      (case owner of
        NONE => ["pub struct " ^ name ^ " {}", "impl " ^ fctor_name f ^ ".ARG for " ^ name ^ " {"]
      | SOME g => ["pub struct " ^ name ^ "<K> {}", "impl<K: " ^ fctor_name g ^ ".ARG> " ^ fctor_name f ^ ".ARG for " ^ name ^ "<K> {"]);
    val numbers =
      (case owner of
        SOME g =>
          ["@overflow(wrap) fn number() -> u32 { K.number() * 1024 + " ^ string_of_int (index_of m) ^ " }",
           "@overflow(wrap) fn base() -> u32 { K.base() + " ^ string_of_int (slot_offset g m) ^ " }",
           "@overflow(wrap) fn code(i: u32) -> u32 { K.code(i + " ^ string_of_int (closure_offset g m) ^ ") }",
           "@overflow(wrap) fn fun_(i: u32) -> V { K.fun_(i + " ^ string_of_int (closure_offset g m) ^ ") }"]
      | NONE =>
          let
            val es = instance_entries (IM (m, NONE));
            fun arms f = map_index (fn (i, e) => (i, f (entry_key e))) es;
            val ws = arms (fn k => Symtab.lookup (! words) k) |> map_filter (fn (i, SOME w) => SOME (string_of_int i ^ " => " ^ hex w) | _ => NONE);
            val fs = arms (fn k => Symtab.lookup (! statics) k |> Option.map (fn _ => static_address k)) |> map_filter (fn (i, SOME a) => SOME (string_of_int i ^ " => " ^ string_of_int a) | _ => NONE);
            fun table [] = "0" | table xs = "match i { " ^ commas xs ^ ", _ => 0 }";
          in
            ["fn number() -> u32 { " ^ string_of_int (index_of m) ^ " }",
             "fn base() -> u32 { " ^ string_of_int (the_default 0 (Inttab.lookup (! instance_base) (marker_id m))) ^ " }",
             "fn code(i: u32) -> u32 { " ^ table ws ^ " }",
             "fn fun_(i: u32) -> V { V { r: " ^ table fs ^ " } }"]
          end);
  in maps impl (filter is_used calls) @ maps value (filter is_used values) @ head @ indent_lines 4 (numbers @ collects) @ ["}", ""] end;

fun first_line cs dflt = fold (fn c => fn m => let val l = #l1 (code_loc c) in if l > 0 andalso l < m then l else m end) cs dflt;

fun item_lines source it =
  (case it of
    Fun (c, inner) =>
      if not (exists is_written (c :: inner)) then []
      else flush (#l1 (code_loc c)) @ maps function_lines inner @ function_lines c
  | Eval (e, inner, line) =>
      let val consts = slot_consts e
      in maps function_lines inner @ consts @ (if null consts then [] else [""]) end
  | Skip e => slot_consts e
  | Inst (m, _, l) => flush (#l1 l) @ marker_lines m
  | Note l =>
      let val before_it = flush (#l1 l)
      in ignore (flush (#l2 l + 1)); before_it @ source_lines source l @ [""] end
  | Data (l, cs) =>
      let val before_it = flush (#l1 l)
      in ignore (flush (#l2 l + 1)); before_it @ source_lines source l @ map con_line cs @ [""] end
  | Functor (f, its, l) =>
      let
        val init = the (Inttab.lookup (! Whole.fctor_inits) (fctor_id f));
        val head = flush (#l1 l) @ functor_head f;
        val body = maps (item_lines source) its;
      in head @ body @ maps function_lines (Whole.parts_of init) @ function_lines init end);


(* files *)

type target = {path: string, source: string option};

(*A path that does not depend on where the reference was built.*)
val roots = Unsynchronized.ref ([]: (string * string * string) list);   (*prefix in the dump, directory of the result, directory of the source*)

fun target_of file : target option =
  get_first (fn (prefix, dir, src) =>
    (case try (unprefix prefix) file of
      SOME rest =>
        let
          val rest' = String.translate (fn #"." => "." | c => String.str c) rest;
          val stem = perhaps (try (unsuffix ".ML")) (perhaps (try (unsuffix ".sml")) (perhaps (try (unsuffix ".sig")) rest'));
          val stem = String.translate (fn #"." => "_" | c => String.str c) stem;
          (*files with such names are taken for tests*)
          val stem = if exists (fn e => String.isSuffix e stem) ["_spec", "_test", "_tests"] then stem ^ "_ml" else stem;
        in SOME {path = dir ^ stem ^ ".blood", source = SOME (src ^ rest)} end
    | NONE => NONE)) (! roots);

fun read_source name =
  let val s = TextIO.openIn name in TextIO.inputAll s before TextIO.closeIn s end;

fun make_directory dir =
  if dir = "" orelse (OS.FileSys.isDir dir handle OS.SysErr _ => false) then ()
  else (make_directory (OS.Path.dir dir); OS.FileSys.mkDir dir);

fun write_file name lines =
  let
    val _ = make_directory (OS.Path.dir name);
    val s = TextIO.openOut name;
  in List.app (fn l => (TextIO.output (s, l); TextIO.output (s, "\n"))) lines; TextIO.closeOut s end;

fun is_blank l = l = "";
fun squeeze ("" :: "" :: ls) = squeeze ("" :: ls)
  | squeeze (l :: ls) = l :: squeeze ls
  | squeeze [] = [];

end;
