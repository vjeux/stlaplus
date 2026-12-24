(*  Title:      tables.ML

Calls of closures, and the constants that lie in the heap from the start.
*)

structure Tables =
struct

open Core Files;

fun params_text n = map (fn i => "a" ^ string_of_int i) (1 upto n);
fun typed xs = map (fn x => x ^ ": V") xs;
val effects = " needs { Os } fails { Ex }";

(*The version with one argument more, if it is in the output.*)
fun longer_of c = (case Direct.longer_of c of SOME c' => if reached_code c' then SOME c' else NONE | NONE => NONE);

(*How many values the closures of a function have.*)
fun stored_values ({code, given, ...}: entry) = length (code_env code) + Integer.sum (map par_size (take given (code_pars code)));

(*The table reads the values of a closure and hands them over, if there are registers for them and the n arguments.*)
fun handed_over e n = let val k = stored_values e in if k + n <= 5 then SOME k else NONE end;
fun value_names k = map (fn i => "c" ^ string_of_int i) (1 upto k);

(*The call of the function that belongs to a number, for the values c1, c2, .. or a closure f and arguments a1, a2, ..*)
fun call_text xs (e as {code, inst, ...}: entry) handed =
  let
    val params = code_params code;
    val (stored, passed) = chop (stored_values e) params;
    fun arg (v: var) x = (case #rep v of RB => x ^ ".b()" | RU => "()" | RV => x);
    val args =
      map_index (fn (j, v) => arg v (if handed then "c" ^ string_of_int (j + 1) else "f.a(" ^ string_of_int (j + 1) ^ ", mem)")) stored @
      map2 arg passed xs;
    val {fails, ...} = Analysis.code_props code;
    val call = Gen.code_text code inst ^ "(" ^ commas (args @ ["mut vm"]) ^ ")" ^ (if fails then "?" else "");
  in
    (if null stored orelse handed then "" else "let mem = whole(vm.mem); ") ^
    (case code_ret code of
      RV => call
    | RB => "vbool(" ^ call ^ ")"
    | RU => call ^ "; unit")
  end;

fun shape_size ns = Integer.sum ns;

(*Larger tables take the compiler too long: the functions that are called most often are in the first one, see `often` in files.ML.*)
val first_size = 512;
val group = 128;
fun chunk [] = []
  | chunk es = let val (a, b) = chop group es in a :: chunk b end;

fun shape_id name = the (Symtab.lookup (! shape_ids) name);

fun entry_call name i e xs =
  "call_" ^ name ^ "_n" ^ string_of_int i ^ "(" ^
    commas ((case handed_over e (length xs) of SOME k => map_index (fn (j, _) => "f.a(" ^ string_of_int (j + 1) ^ ", mem)") (value_names k) | NONE => ["f"]) @ xs @ ["mut vm"]) ^ ")?";

(*The way from the number of a function to its call: a function of its own for each, with the same arguments as the table, so
  that nothing has to be saved in the table.*)
fun call_functions name ns =
  let
    val xs = params_text (shape_size ns);
    val params = commas ("f: V" :: typed xs) ^ ", mut vm: VM";
    fun entry_fn_of name xs (i, e) =
      let
        val (handed, ps) =
          (case handed_over e (length xs) of
            SOME k => (true, commas (typed (value_names k @ xs) @ ["mut vm: VM"]))
          | NONE => (false, commas ("f: V" :: typed xs @ ["mut vm: VM"])));
      in "@inline(never) fn call_" ^ name ^ "_n" ^ string_of_int i ^ "(" ^ ps ^ ") -> V" ^ effects ^ " { " ^ call_text xs e handed ^ " }" end;
    val entry_fn = entry_fn_of name xs;
    val es = Symtab.lookup_list (! shape_entries) name;
    val call_args = commas ("f" :: xs @ ["mut vm"]);
    fun group_fn (g, es) =
      ["@inline(never) fn call_" ^ name ^ "_g" ^ string_of_int g ^ "(" ^ params ^ ", i: u32) -> V" ^ effects ^ " {",
       "    let mem = whole(vm.mem)", "    match i {"] @
      map_index (fn (i, e) => "        " ^ string_of_int i ^ " => return " ^ entry_call name (first_size + g * group + i) e xs) es @
      ["        _ => fail no_function(f, mut vm)", "    }", "}"];
    val groups = map_index I (chunk (drop first_size es));
    val more =
      if null groups then []
      else
        ["@inline(never) @overflow(wrap) fn ap_" ^ name ^ "_more(" ^ params ^ ") -> V" ^ effects ^ " {",
         "    let i = f.field(0, vm).r - " ^ hex (base_codes + shape_id name * 1048576 + first_size),
         "    match i / " ^ string_of_int group ^ " {"] @
        map (fn (g, _) => "        " ^ string_of_int g ^ " => return call_" ^ name ^ "_g" ^ string_of_int g ^ "(" ^ call_args ^ ", i % " ^ string_of_int group ^ ")?") groups @
        ["        _ => fail no_function(f, mut vm)", "    }", "}"];
    (*the versions with one argument more, for the first table*)
    val longer = map_index I (take first_size es) |> map_filter (fn (i, {code, inst, given}) =>
      longer_of code |> Option.map (fn c => (i, {code = c, inst = inst, given = given}: entry)));
    fun longer_fn (i, e) = entry_fn_of (name ^ "_x") (xs @ ["y"]) (i, e);
  in more @ maps group_fn groups @ map_index entry_fn es @ map longer_fn longer @ [""] end;

(*Whether a function of this shape has a version with one argument more.*)
fun has_longer name = exists (fn {code, ...} => is_some (longer_of code)) (take first_size (Symtab.lookup_list (! shape_entries) name));

(*Every shape for which the program has calls, and the remaining shapes of such calls.*)
fun all_ap_shapes () =
  let
    fun suffixes [] = [] | suffixes (n :: ns) = (n :: ns) :: suffixes ns;
    val aps = Symtab.dest (! Gen.ap_shapes);
    (*calls with one argument more: any shape of a function, then 1*)
    val more = if exists (fn (_, ns) => length ns = 2 andalso List.last ns = 1) aps then map (fn (_, ns) => ns @ [1]) (filter (has_longer o #1) (Symtab.dest (! Gen.shapes))) else [];
    val shapes = maps (fn (_, ns) => suffixes ns) aps @ more @ map #2 (Symtab.dest (! Gen.shapes));
  in Symtab.dest (Symtab.build (fold (fn ns => Symtab.update (Gen.shape_text ns, ns)) shapes)) end;

(*ap_S: calls a closure with arguments of shape S. Functions of just this shape are in its table; those of another shape S' go
  through ap_S_other, which only jumps, to ap_S_as_S' if there is more to do than to load some fields.*)
fun ap_functions shapes name ns =
  let
    val n = shape_size ns;
    val xs = params_text n;
    val args = "f" :: xs;
    fun split _ [] = []
      | split i (k :: ks) = map (fn j => "a" ^ string_of_int j) (i upto i + k - 1) :: split (i + k) ks;
    val parts = split 1 ns;
    val call_args = commas (args @ ["mut vm"]);
    val sign = "(" ^ commas (typed args) ^ ", mut vm: VM) -> V" ^ effects ^ " {";
    fun packed xs = Gen.arity "tup" (length xs) ^ "(" ^ commas (xs @ ["whole(vm.mem)", "mut vm"]) ^ ")";
    (*an argument in the form that the function takes, and whether it is a new object*)
    fun convert [] 1 = SOME (["unit"], false)
      | convert xs 1 = SOME (if length xs = 1 then (xs, false) else ([packed xs], true))
      | convert xs k =
          if length xs = k then SOME (xs, false)
          else (case xs of [x] => SOME (map (fn i => x ^ ".field(" ^ string_of_int i ^ ", vm)") (0 upto k - 1), false) | _ => NONE);
    fun case_of (name', ns') =
      let
        val m = Int.min (length ns, length ns');
        val given = map2 convert (take m parts) (take m ns');
        val later = flat (drop m parts);
      in
        if name' = name orelse exists is_none given then NONE
        else
          let
            val vs = maps (#1 o the) given;
            val call = "ap_" ^ name' ^ "(" ^ commas ("f" :: vs @ ["mut vm"]) ^ ")?";
            val rest = "ap_" ^ Gen.shape_text (drop m ns);
            val jump = not (exists (#2 o the) given) andalso length ns' >= length ns;
            val longer = Gen.shape_text (ns' @ [1]);
            val lines =
              if length ns' > length ns then ["return " ^ Gen.arity "extend" (length vs) ^ "(" ^ commas (["f", string_of_int m] @ vs @ ["mut vm"]) ^ ")"]
              else if length ns' = length ns then ["return " ^ call]
              else if later <> [] andalso drop m ns = [1] andalso longer <> name andalso has_longer name' then
                (*there may be a version that takes the last argument, too*)
                ["return ap_" ^ longer ^ "(" ^ commas ("f" :: vs @ later @ ["mut vm"]) ^ ")?"]
              else if null later then ["let g = " ^ call, "return " ^ rest ^ "(g, mut vm)?"]
              else
                ["let s = vm.sp"] @ map_index (fn (i, x) => "let _ = vm.keep(" ^ x ^ ", s, " ^ string_of_int i ^ ")") later @
                ["let g = " ^ call, "vm.sp = s", "return " ^ rest ^ "(" ^ commas ("g" :: later @ ["mut vm"]) ^ ")?"];
          in SOME (name', if jump then (hd lines, []) else ("return ap_" ^ name ^ "_as_" ^ name' ^ "(" ^ call_args ^ ")?", lines)) end
      end;
    val cases = map_filter case_of shapes;
    val es = Symtab.lookup_list (! shape_entries) name;
    val cases = if length es > first_size then (name, ("return ap_" ^ name ^ "_more(" ^ call_args ^ ")?", [])) :: cases else cases;
    (*what comes most often: a function that gives a function for its first argument; a pair for a function of two; one more argument*)
    val often =
      (case ns of
        [1] => (if length es > first_size then ["1"] else []) @ ["2", "1_1"]
      | [_] => ["1"]
      | k :: _ => [string_of_int k]
      | [] => []) |> map_filter (fn s => AList.lookup (op =) cases s |> Option.map (pair s));
    (*functions of this shape without its last argument that have a version with it come first: they are called most often*)
    val (front, last) = (case split_last ns of (b, l) => (Gen.shape_text b, l)) handle List.Empty => ("", 0);
    val longer =
      if last <> 1 orelse length ns < 2 then []
      else map_index I (take first_size (Symtab.lookup_list (! shape_entries) front))
        |> map_filter (fn (i, e as {code, ...}) => if is_some (longer_of code) then SOME (i, e) else NONE);
    val own = if null longer then name else name ^ "_own";
  in
    (if null longer then []
     else
      ["@overflow(wrap) pub fn ap_" ^ name ^ sign,
       "    let mem = whole(vm.mem)", "    match f.a(0, mem).r - " ^ hex (base_codes + shape_id front * 1048576) ^ " {"] @
      map (fn (i, e) => "        " ^ string_of_int i ^ " => return " ^ entry_call (front ^ "_x") i e xs) longer @
      ["        _ => return ap_" ^ own ^ "(" ^ call_args ^ ")?", "    }", "}"]) @
    ["@overflow(wrap) " ^ (if null longer then "pub " else "") ^ "fn ap_" ^ own ^ sign] @
    (if null es then ["    return ap_" ^ name ^ "_other(" ^ call_args ^ ")?"]
     else
      ["    let mem = whole(vm.mem)", "    match f.a(0, mem).r - " ^ hex (base_codes + shape_id name * 1048576) ^ " {"] @
      map_index (fn (i, e) => "        " ^ string_of_int i ^ " => return " ^ entry_call name i e xs) (take first_size es) @
      ["        _ => return ap_" ^ name ^ "_other(" ^ call_args ^ ")?", "    }"]) @
    ["}",
     "/// The same after a look at the limit, for functions that have not done that themselves.",
     "pub fn look_ap_" ^ name ^ sign,
     "    if vm.full() { return ap_" ^ name ^ "_wait(" ^ call_args ^ ")? }",
     "    return ap_" ^ name ^ "(" ^ call_args ^ ")?",
     "}",
     "@cold fn ap_" ^ name ^ "_wait" ^ sign,
     "    if " ^ Gen.arity "poll" (length args) ^ "(" ^ call_args ^ ") { fail interrupted(mut vm) }",
     "    ap_" ^ name ^ "(" ^ call_args ^ ")?",
     "}",
     "/// A function that takes them in another shape, more of them, or fewer.",
     "@inline(never) fn ap_" ^ name ^ "_other" ^ sign,
     "    let c = f.field(0, vm).r"] @
    map (fn (name', (jump, _)) => "    if (c >> 20) == " ^ string_of_int (2048 + shape_id name') ^ " { " ^ jump ^ " }") often @
    ["    match (c >> 20) & 0x7ff {"] @
    map (fn (name', (jump, _)) => "        " ^ string_of_int (shape_id name') ^ " => " ^ jump ^ ",") (filter_out (fn (s, _) => AList.defined (op =) often s) cases) @
    ["        _ => fail no_function(f, mut vm),", "    }", "}"] @
    maps (fn (name', (_, lines)) =>
      if null lines then [] else ["@inline(never) fn ap_" ^ name ^ "_as_" ^ name' ^ sign] @ map (prefix "    ") lines @ ["}"]) cases @ [""]
  end;

(*apply: one argument for a function of any shape.*)
fun apply_function shapes =
  let
    fun case_of (name, ns) =
      let
        val k = hd ns;
        val fields = if k = 1 then ["x"] else map (fn i => "x.field(" ^ string_of_int i ^ ", vm)") (0 upto k - 1);
      in
        "        " ^ string_of_int (shape_id name) ^ " => " ^
        (if length ns = 1 then "return ap_" ^ name ^ "(" ^ commas ("f" :: fields @ ["mut vm"]) ^ ")?,"
         else "return " ^ Gen.arity "extend" (length fields) ^ "(" ^ commas (["f", "1"] @ fields @ ["mut vm"]) ^ "),")
      end;
  in
    ["/// Gives a function its first argument, which is one value here.",
     "pub fn apply(f: V, x: V, mut vm: VM) -> V" ^ effects ^ " {",
     "    let c = f.field(0, vm).r",
     "    match (c >> 20) & 0x7ff {"] @ map case_of shapes @ ["        _ => fail no_function(f, mut vm),", "    }", "}", ""]
  end;


(* functions for each number of values that is used *)

fun numbers name = sort int_ord (Inttab.keys (the_default Inttab.empty (Symtab.lookup (! Gen.arities) name)));
fun frames names = sort_distinct (prod_ord int_ord int_ord) (map (fn n => (n div 1000, n mod 1000)) (maps numbers names));

fun object_function name first header n =
  let val xs = params_text n in
    ["@inline(always) @overflow(wrap) pub fn " ^ name ^ string_of_int n ^ "(" ^ commas (first @ typed xs @ ["mem: [std.sync.Atomic<u32>]", "mut vm: VM"]) ^ ") -> V {",
     "    let p = vm.alloc(" ^ string_of_int (n + (if name = "closure" then 2 else 1)) ^ ")",
     "    let m = words(p, " ^ string_of_int (n + (if name = "closure" then 2 else 1)) ^ ", mem)",
     "    put(m, 0, " ^ header n ^ ")"] @
    (if name = "closure" then ["    put(m, 1, c)"] @ map_index (fn (i, x) => "    put(m, " ^ string_of_int (i + 2) ^ ", " ^ x ^ ".r)") xs
     else map_index (fn (i, x) => "    put(m, " ^ string_of_int (i + 1) ^ ", " ^ x ^ ".r)") xs) @
    ["    V { r: p }", "}"]
  end;

(*A closure that has more values than the old one: a function that got some of its arguments.*)
fun extend_function n =
  let val xs = params_text n in
    ["@inline(never) @overflow(wrap) pub fn extend" ^ string_of_int n ^ "(" ^ commas (["f: V", "args: u32"] @ typed xs @ ["mut vm: VM"]) ^ ") -> V {",
     "    let n = vm.ld(f.r) >> 16",
     "    let p = vm.longer(f, args, n, " ^ string_of_int n ^ ")",
     "    let m = vm.words(p + n + 1, " ^ string_of_int n ^ ")"] @
    map_index (fn (i, x) => "    put(m, " ^ string_of_int i ^ ", " ^ x ^ ".r)") xs @
    ["    V { r: p }", "}"]
  end;

fun list_function n =
  let val xs = params_text n in
    ["@overflow(wrap) pub fn list" ^ string_of_int n ^ "(" ^ commas (typed xs @ ["mem: [std.sync.Atomic<u32>]", "mut vm: VM"]) ^ ") -> V {",
     "    let p = vm.alloc(" ^ string_of_int (3 * n) ^ ")",
     "    let m = words(p, " ^ string_of_int (3 * n) ^ ", mem)"] @
    maps (fn (i, x) =>
      ["    put(m, " ^ string_of_int (3 * i) ^ ", header(0, 2))",
       "    put(m, " ^ string_of_int (3 * i + 1) ^ ", " ^ x ^ ".r)",
       "    put(m, " ^ string_of_int (3 * i + 2) ^ ", " ^ (if i = n - 1 then "nil.r" else "p + " ^ string_of_int (3 * i + 3)) ^ ")"]) (map_index I xs) @
    ["    V { r: p }", "}"]
  end;

(*With an interrupt that waits, a function that can fail does so here. A look can move the frame. The last m values are needed
  for the call that comes next, but not after it: they are only saved for the look.*)
fun enter_functions (k, m) =
  let
    val xs = params_text (k + m);
    val (kept, passing) = chop k xs;
    val k' = string_of_int k;
    val pause = if m = 0 then "vm.pause(" ^ k' ^ ")" else "pause" ^ string_of_int m ^ "(" ^ commas (passing @ [k', "mut vm"]) ^ ")";
    fun lines kind effect act =
      ["@inline(always) @overflow(wrap) pub fn enter" ^ kind ^ Gen.frame_text k m ^ "(" ^ commas (typed xs @ ["mem: [std.sync.Atomic<u32>]", "mut vm: VM"]) ^ ") -> u32 needs { Os }" ^ effect ^ " {",
       "    let sf = vm.sp"] @
      (if k = 0 then []
       else
        ["    let m = words(sf, " ^ k' ^ ", mem)"] @
        map_index (fn (i, x) => "    put(m, " ^ string_of_int i ^ ", " ^ x ^ ".r)") kept @
        ["    vm.sp = sf + " ^ k']) @
      ["    if vm.full() { " ^ act ^ "; sf = vm.sp - " ^ k' ^ " }",
       "    sf",
       "}"];
  in
    lines "" " fails { Ex }" ("if " ^ pause ^ " { fail interrupted(mut vm) }") @
    lines "_quiet" "" ("let _ = " ^ pause)
  end;

(*A look with m values more, behind a frame of n.*)
fun pause_function m =
  let val xs = params_text m; val m' = string_of_int m in
    ["@cold @overflow(wrap) fn pause" ^ m' ^ "(" ^ commas (typed xs @ ["n: u32", "mut vm: VM"]) ^ ") -> bool needs { Os } {",
     "    let sp = vm.sp"] @
    map_index (fn (i, x) => "    vm.st(sp + " ^ string_of_int i ^ ", " ^ x ^ ".r)") xs @
    ["    vm.sp = sp + " ^ m',
     "    let r = vm.pause(n + " ^ m' ^ ")",
     "    vm.sp -= " ^ m',
     "    r",
     "}"]
  end;

fun enter_if_functions (k, m) =
  let
    val xs = params_text (k + m);
    val ps = "(on: bool, " ^ commas (typed xs @ ["mem: [std.sync.Atomic<u32>]", "mut vm: VM"]) ^ ") -> u32 needs { Os }";
    val n' = Gen.frame_text k m;
    val args = commas (xs @ ["mem", "mut vm"]);
  in
    ["@inline(always) pub fn enter_if" ^ n' ^ ps ^ " fails { Ex } { if on { enter" ^ n' ^ "(" ^ args ^ ")? } else { 0 } }",
     "@inline(always) pub fn enter_if_quiet" ^ n' ^ ps ^ " { if on { enter_quiet" ^ n' ^ "(" ^ args ^ ") } else { 0 } }"]
  end;

(*Answers whether an interrupt has to be raised.*)
fun poll_function n =
  let val xs = params_text n in
    ["@inline(always) pub fn poll" ^ string_of_int n ^ "(" ^ commas (typed xs @ ["mut vm: VM"]) ^ ") -> bool needs { Os } { vm.full() && poll" ^
       string_of_int n ^ "_slow(" ^ commas (xs @ ["mut vm"]) ^ ") }",
     "@cold @overflow(wrap) fn poll" ^ string_of_int n ^ "_slow(" ^ commas (typed xs @ ["mut vm: VM"]) ^ ") -> bool needs { Os } {",
     "    let sf = vm.sp"] @
    map_index (fn (i, x) => "    vm.st(sf + " ^ string_of_int i ^ ", " ^ x ^ ".r)") xs @
    ["    vm.sp = sf + " ^ string_of_int n,
     "    let r = vm.pause(0)",
     "    vm.sp = sf",
     "    r",
     "}"]
  end;

(*waitsM: whether a function with M arguments more does nothing but answer a function, see waits.ML. For what is not in the first
  table the answer is no: then the program does everything in the order of the source.*)
fun waits_function m =
  let
    val shapes = Symtab.dest (! Gen.shapes);
    fun call (i, k) = "waits" ^ string_of_int k ^ "(f.a(" ^ string_of_int (i + 1) ^ ", mem), vm)";
    fun table (name, _) =
      let
        val arms = map_index I (take first_size (Symtab.lookup_list (! shape_entries) name)) |> map_filter (fn (i, {code, given, ...}) =>
          Waits.closure_conds code given m |> Option.map (fn cs =>
            "            " ^ string_of_int i ^ " => " ^ (if null cs then "true" else space_implode " && " (map call cs))));
      in
        if null arms then []
        else ["        " ^ string_of_int (shape_id name) ^ " => match c & 0xfffff {"] @ arms @ ["            _ => false", "        }"]
      end;
    val waiting = filter (fn (_, ns) => length ns > m) shapes;
  in
    ["/// Whether f does nothing when it gets " ^ string_of_int m ^ " more, but answers a function.",
     "@overflow(wrap) pub fn waits" ^ string_of_int m ^ "(f: V, vm: VM) -> bool {",
     "    let mem = whole(vm.mem)",
     "    let c = f.a(0, mem).r",
     "    match (c >> 20) & 0x7ff {"] @
    (if null waiting then [] else ["        " ^ space_implode " | " (map (string_of_int o shape_id o #1) waiting) ^ " => true"]) @
    maps table (filter (fn (_, ns) => length ns <= m) shapes) @
    ["        _ => false", "    }", "}", ""]
  end;

fun calls_file namespace =
  let
    val shapes = Symtab.dest (! Gen.shapes);
    val aps = maps (fn (name, ns) => ap_functions shapes name ns) (all_ap_shapes ());
    val calls = maps (fn (name, ns) => call_functions name ns) shapes;
    val apply = apply_function shapes;
  in
    ["namespace " ^ namespace, "",
     "// Calls of functions that are values. The first word of a closure has the shape of the arguments that it waits for",
     "// and the number of its function among those of this shape: a number for each argument, 1 for a value, n for a tuple",
     "// that is passed as n values, 0 for ().", ""] @ apply @ aps @ maps waits_function (! Waits.numbers) @ calls
  end;

fun objects_file namespace =
  ["namespace " ^ namespace, "",
   "// Tuples, constructors, closures, lists and frames, one function for each size that the program uses.", ""] @
  maps (fn n => object_function "tup" [] (fn n => "header(0, " ^ string_of_int n ^ ")") n) (numbers "tup") @
  maps (fn n => object_function "con" ["tag: u32"] (fn n => "header(tag, " ^ string_of_int n ^ ")") n) (numbers "con") @
  maps (fn n => object_function "closure" ["c: u32"] (fn n => "closure_header(" ^ string_of_int (n + 1) ^ ")") n) (numbers "closure") @
  maps extend_function (numbers "extend") @ maps list_function (numbers "list") @
  maps enter_functions (frames ["enter", "enter_quiet", "enter_if", "enter_if_quiet"]) @
  maps pause_function (sort_distinct int_ord (filter (fn m => m > 0) (map #2 (frames ["enter", "enter_quiet", "enter_if", "enter_if_quiet"])))) @
  maps enter_if_functions (frames ["enter_if", "enter_if_quiet"]) @ maps poll_function (numbers "poll");


(* constants *)

fun escape s =
  String.translate (fn c =>
    if Char.isAlphaNum c orelse Char.contains " _.,:;()[]<>=+-*/!?#@&|^'`{}" c then String.str c
    else "%" ^ StringCvt.padLeft #"0" 2 (Int.fmt StringCvt.HEX (Char.ord c))) s;

(*One long constant, in pieces that a compiler likes.*)
fun data_consts name items =
  let
    fun pieces [] _ acc = [rev acc]
      | pieces (x :: xs) n acc =
          if n + size x > 60000 andalso not (null acc) then rev acc :: pieces xs (size x) [x]
          else pieces xs (n + size x + 1) (x :: acc);
    val ps = pieces items 0 [];
  in
    map_index (fn (i, xs) => "const " ^ name ^ "_" ^ string_of_int i ^ ": str = \"" ^ String.concat (map (fn x => x ^ "\\n") xs) ^ "\"") ps @
    ["pub fn " ^ name ^ "() -> [str; " ^ string_of_int (length ps) ^ "] { [" ^ commas (map (fn i => name ^ "_" ^ string_of_int i) (0 upto length ps - 1)) ^ "] }"]
  end;

fun comment_of s =
  let val t = String.toString s in if size t <= 100 then t else String.substring (t, 0, 97) ^ "..." end;

(*The texts of all programs, as the compiler reads them: numbers of names and directories of files can differ.*)
fun normal_text s =
  let
    val n = size s;
    fun char i = if i < n then String.sub (s, i) else #"\000";
    fun is_path c = Char.isAlphaNum c orelse Char.contains "_./~+-$" c;
    fun digits i = if Char.isDigit (char i) then digits (i + 1) else i;
    fun run i = if i < n andalso is_path (char i) then run (i + 1) else i;
    fun last_part w = (case String.fields (fn c => c = #"/") w of [w] => w | ws => List.last ws);
    fun number w =
      if String.isPrefix "Isabelle" w andalso Char.isDigit (if size w > 8 then String.sub (w, 8) else #"x") then
        let val rest = Substring.dropl Char.isDigit (Substring.extract (w, 8, NONE)) in "Isabelle#" ^ Substring.string rest end
      else w;
    fun go i acc =
      if i >= n then String.concat (rev acc)
      else if is_path (char i) then
        let val j = run i in go j (number (last_part (String.substring (s, i, j - i))) :: acc) end
      else go (i + 1) (String.str (char i) :: acc);
  in go 0 [] end;

fun programs_file namespace (ps: Program.program list) =
  ["namespace " ^ namespace, "", "// SHA-1 of the text of each program, and its number.", ""] @
  data_consts "program_data" (map (fn p: Program.program => SHA1.rep (SHA1.digest (normal_text (! (#text p)))) ^ " " ^ string_of_int (#number p)) ps);

fun types_file namespace =
  ["namespace " ^ namespace, "", "// Types of values that are printed, see runtime/pretty.blood.", ""] @
  data_consts "type_data" (Types.table ());

fun constants_file namespace =
  let
    val nst = length (! static_list);
    val strings_at = ! slots_end + 2 + 2 * nst;
    val strings = Symtab.dest (! Static.strings) |> map (fn (s, (n, i)) => (i, (n, s))) |> sort (int_ord o apply2 #1) |> map #2;
    val (string_addresses, places_at) = fold_map (fn (_, s) => fn a => (a, a + string_words s)) strings strings_at;
    val address_of = Symtab.make (map2 (fn (_, s) => fn a => (s, a)) strings string_addresses);
    val places = Symtab.dest (! Static.locations) |> map (fn (_, (n, i, l)) => (i, (n, l))) |> sort (int_ord o apply2 #1) |> map #2;
    val ints_at = places_at + 6 * length places;
    val ints = Symtab.dest (! Static.ints) |> map (fn (_, (n, i, k)) => (i, (n, k))) |> sort (int_ord o apply2 #1) |> map #2;
    fun int_words k = 1 + (let fun go (m: int) = if m = 0 then 0 else 1 + go (m div 4294967296) in go (Int.abs k) end) + 1;
    val (int_addresses, packets_at) = fold_map (fn (_, k) => fn a => (a, a + int_words k)) ints ints_at;
    val last = packets_at + 5 * length places;
    val shapes = Symtab.dest (! Gen.shapes);
    (*for each shape with several arguments the closure words after the first one*)
    val next =
      shapes |> map (fn (name, ns) =>
        if length ns < 2 then []
        else Symtab.lookup_list (! shape_entries) name |> map (fn {code, inst, given} =>
          word_of (entry_key {code = code, inst = inst, given = given + 1})));
    fun offsets _ [] = [] | offsets n (l :: ls) = n :: offsets (n + length l) ls;
  in
    ["namespace " ^ namespace, "",
     "// Constants with a fixed place at the start of the heap: strings, places of `raise` in the source, large integers, and",
     "// room for a packet for each of these places.",
     "",
     "pub const SLOTS_END: u32 = " ^ string_of_int (! slots_end),
     "pub const STATIC_CLOSURES: u32 = " ^ string_of_int nst,
     "pub const STRINGS_AT: u32 = " ^ string_of_int strings_at,
     "pub const PLACES_AT: u32 = " ^ string_of_int places_at,
     "pub const INTS_AT: u32 = " ^ string_of_int ints_at,
     "pub const PACKETS_AT: u32 = " ^ string_of_int packets_at,
     "pub const STATIC_END: u32 = " ^ string_of_int last,
     "pub const DEAD: u32 = 0xfff00000", ""] @
    map2 (fn (n, s) => fn a => "/// " ^ comment_of s ^ "\npub const " ^ n ^ ": V = " ^ v_const a) strings string_addresses @ [""] @
    map_index (fn (i, (n, _)) => "pub const " ^ n ^ ": V = " ^ v_const (places_at + 6 * i)) places @ [""] @
    map2 (fn (n, _) => fn a => "pub const " ^ n ^ ": V = " ^ v_const a) ints int_addresses @ [""] @
    data_consts "string_data" (map (escape o #2) strings) @ [""] @
    data_consts "place_data" (map (fn (_, l: Dump.loc) =>
      space_implode " " (map string_of_int [the (Symtab.lookup address_of (#file l)), #l1 l, #p1 l, #l2 l, #p2 l])) places) @ [""] @
    data_consts "packet_data" (map_filter (fn (i, (n, _)) => Symtab.lookup (! Gen.packets) n |> Option.map (fn (t, name, _) =>
      space_implode " " (map string_of_int
        [first_slot + (case top_def t of Slot k => k | _ => raise Fail "packet_data"), the (Symtab.lookup address_of name), i])))
      (map_index I places)) @ [""] @
    data_consts "int_data" (map (Static.signed o #2) ints) @ [""] @
    data_consts "closure_data" (map (unprefix "0x" o word_of o entry_key) (! static_list)) @ [""] @
    data_consts "next_data" (map (fn w => if w = "DEAD" then "fff00000" else unprefix "0x" w) (flat next)) @
    data_consts "next_at_data" (map string_of_int (offsets 0 next))
  end;

end;
