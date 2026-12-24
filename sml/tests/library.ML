(*  Title:      tests/library.ML

What numbers.ML leaves out: mathematical functions, files, directories, paths, names of system errors, texts of exceptions. It works in
a directory library_test of its own.
*)

structure Main =
struct

val seed = Unsynchronized.ref 777;
fun next () = (seed := (! seed * 1103515245 + 12345) mod 2147483648; ! seed div 65536);
fun below n = next () mod n;
fun pick l = nth l (below (length l));
fun bool b = if b then "true" else "false";
fun show x = Real.fmt StringCvt.EXACT x;
fun error_of exn =
  (case exn of
    IO.Io {name, function, cause} => "Io " ^ name ^ " " ^ function ^ " (" ^ error_of cause ^ ")"
  | OS.SysErr (s, e) => "SysErr " ^ s ^ " " ^ (case e of SOME e => OS.errorName e ^ " " ^ OS.errorMsg e | NONE => "none")
  | Fail s => "Fail " ^ s
  | _ => General.exnName exn ^ " " ^ General.exnMessage exn);
val count = Unsynchronized.ref 0;
fun line name f =
  let val res = f () handle exn => "raised " ^ error_of exn
  in TextIO.print (string_of_int (Unsynchronized.inc count) ^ " " ^ name ^ ": " ^ res ^ "\n") end;
fun times n f = if n = 0 then () else (f (); times (n - 1) f);


(* functions of reals *)

val special = [0.0, ~0.0, 1.0, ~1.0, 0.5, 2.0, 10.0, 1.0 / 0.0, ~1.0 / 0.0, 0.0 / 0.0, 1E308, 1E~308, 5E~324, 0.1, 3.0, 100.0, Math.pi, Math.e, 709.0, 710.0, ~745.0, ~746.0];
fun real () = if below 3 = 0 then pick special else
  let val x = Real.fromInt (next () * 65536 + next ()) / Real.fromInt (pick [1, 1000, 65536, 1048576, 4294967296]) in if below 2 = 0 then x else ~ x end;
fun mathematics () =
  let
    val a = real (); val b = real ();
    fun f name g = line (name ^ " " ^ show a) (fn () => show (g a));
    val _ = f "sin" Math.sin; val _ = f "cos" Math.cos; val _ = f "tan" Math.tan; val _ = f "atan" Math.atan; val _ = f "asin" Math.asin; val _ = f "acos" Math.acos;
    val _ = f "exp" Math.exp; val _ = f "ln" Math.ln; val _ = f "log10" Math.log10; val _ = f "sqrt" Math.sqrt;
    val _ = line ("pow " ^ show a ^ " " ^ show b) (fn () => show (Math.pow (a, b)));
    val _ = line ("atan2 " ^ show a ^ " " ^ show b) (fn () => show (Math.atan2 (a, b)));
  in () end;


(* files *)

val dir = "library_test";
fun path s = dir ^ "/" ^ s;
fun put name s = let val f = TextIO.openOut (path name) in (TextIO.output (f, s); TextIO.closeOut f) end;
fun get name = let val f = TextIO.openIn (path name); val s = TextIO.inputAll f in (TextIO.closeIn f; s) end;
fun digest s = if size s > 60 then string_of_int (size s) ^ " " ^ SHA1.rep (SHA1.digest s) else String.toString s;
fun remove d =
  let
    val s = OS.FileSys.openDir d;
    fun go () = (case OS.FileSys.readDir s of
        NONE => OS.FileSys.closeDir s
      | SOME n => let val p = d ^ "/" ^ n in ((if OS.FileSys.isDir p andalso not (OS.FileSys.isLink p) then remove p else OS.FileSys.remove p); go ()) end);
  in (go (); OS.FileSys.rmDir d) end;
fun entries d =
  let
    val s = OS.FileSys.openDir d;
    fun go l = (case OS.FileSys.readDir s of NONE => (OS.FileSys.closeDir s; sort string_ord l) | SOME n => go (n :: l));
  in commas (go []) end;

fun files () =
  let
    val _ = remove dir handle _ => ();
    val _ = line "mkDir" (fn () => (OS.FileSys.mkDir dir; bool (OS.FileSys.isDir dir)));
    val _ = line "mkDir twice" (fn () => (OS.FileSys.mkDir dir; "done"));
    val _ = line "mkDir deep" (fn () => (OS.FileSys.mkDir (path "a/b/c"); "done"));
    val _ = line "isDir missing" (fn () => bool (OS.FileSys.isDir (path "none")));
    val _ = [0, 1, 5, 100, 4095, 4096, 4097, 65536, 200000] |> List.app (fn n =>
      let val s = String.implode (List.tabulate (n, fn i => Char.chr ((i * 7 + i div 256) mod 256))); val name = "f" ^ string_of_int n in
        line ("write and read " ^ string_of_int n) (fn () => (put name s; digest (get name) ^ " " ^ bool (get name = s) ^ " " ^ Int.toString (OS.FileSys.fileSize (path name))))
      end);
    val _ = line "openIn missing" (fn () => get "none");
    val _ = line "openIn directory" (fn () => let val f = TextIO.openIn dir in TextIO.inputAll f end);
    val _ = line "openOut in missing directory" (fn () => (put "none/x" "a"; "done"));
    val _ = line "openAppend" (fn () => let val f = TextIO.openAppend (path "f5") in (TextIO.output (f, "more"); TextIO.closeOut f; digest (get "f5")) end);
    val _ = put "lines" "first\nsecond\n\nfourth without end";
    val _ = line "inputLine" (fn () =>
      let val f = TextIO.openIn (path "lines"); fun go l = (case TextIO.inputLine f of SOME s => go (String.toString s :: l) | NONE => rev l); val ls = go []
      in commas ls ^ " " ^ bool (TextIO.endOfStream f) ^ " " ^ String.toString (TextIO.inputAll f) ^ (TextIO.closeIn f; "") end);
    val _ = line "inputN and lookahead" (fn () =>
      let
        val f = TextIO.openIn (path "lines"); val a = TextIO.inputN (f, 3); val b = TextIO.lookahead f; val c = TextIO.input1 f; val d = TextIO.inputN (f, 0); val e = TextIO.inputN (f, 1000); val g = TextIO.input1 f; val h = TextIO.lookahead f;
        fun ch NONE = "none" | ch (SOME c) = Char.toString c;
      in (TextIO.closeIn f; commas (map String.toString [a, ch b, ch c, d, e, ch g, ch h])) end);
    val _ = line "canInput" (fn () => let val f = TextIO.openIn (path "lines") in (case TextIO.canInput (f, 5) of SOME n => bool (n > 0) | NONE => "none") ^ (TextIO.closeIn f; "") end);
    val _ = line "read after close" (fn () => let val f = TextIO.openIn (path "lines") in (TextIO.closeIn f; String.toString (TextIO.inputAll f) ^ "|" ^ bool (TextIO.endOfStream f)) end);
    val _ = line "write after close" (fn () => let val f = TextIO.openOut (path "x") in (TextIO.closeOut f; TextIO.output (f, "a"); "done") end);
    val _ = line "scanStream" (fn () => let val f = TextIO.openString "  42 rest" in (case TextIO.scanStream (Int.scan StringCvt.DEC) f of SOME n => Int.toString n | NONE => "none") ^ TextIO.inputAll f end);
    val _ = line "binary" (fn () =>
      let
        val f = BinIO.openOut (path "bin"); val v = Word8Vector.tabulate (1000, fn i => Word8.fromInt (i * 3)); val _ = (BinIO.output (f, v); BinIO.output1 (f, 0wxFF); BinIO.closeOut f);
        val g = BinIO.openIn (path "bin"); val a = BinIO.inputN (g, 10); val b = BinIO.input1 g; val c = BinIO.inputAll g; val _ = BinIO.closeIn g;
      in Int.toString (Word8Vector.length a) ^ " " ^ (case b of SOME w => Word8.toString w | NONE => "none") ^ " " ^ Int.toString (Word8Vector.length c) ^ " " ^ Word8.toString (Word8Vector.sub (c, 989)) ^ " " ^ SHA1.rep (SHA1.digest (Byte.bytesToString c)) end);
    val _ = line "buffers" (fn () =>
      let
        val f = TextIO.openOut (path "buf"); val _ = TextIO.StreamIO.setBufferMode (TextIO.getOutstream f, IO.LINE_BUF);
        val _ = TextIO.output (f, "abc"); val a = get "buf"; val _ = TextIO.output (f, "d\ne"); val b = get "buf"; val _ = TextIO.flushOut f; val c = get "buf"; val _ = TextIO.closeOut f;
      in commas (map String.toString [a, b, c]) end);
    val _ = line "rename" (fn () => (OS.FileSys.rename {old = path "x", new = path "y"}; bool (OS.FileSys.access (path "x", [])) ^ bool (OS.FileSys.access (path "y", []))));
    val _ = line "rename missing" (fn () => (OS.FileSys.rename {old = path "none", new = path "z"}; "done"));
    val _ = line "remove missing" (fn () => (OS.FileSys.remove (path "none"); "done"));
    val _ = line "remove directory" (fn () => (OS.FileSys.remove dir; "done"));
    val _ = line "rmDir not empty" (fn () => (OS.FileSys.rmDir dir; "done"));
    val _ = line "access" (fn () => commas (map (fn l => bool (OS.FileSys.access (path "y", l))) [[], [OS.FileSys.A_READ], [OS.FileSys.A_WRITE], [OS.FileSys.A_READ, OS.FileSys.A_WRITE], [OS.FileSys.A_EXEC]]));
    val _ = line "entries" (fn () => entries dir);
    val _ = line "openDir missing" (fn () => entries (path "none"));
    val _ = line "fullPath" (fn () => bool (OS.FileSys.fullPath dir = OS.FileSys.getDir () ^ "/" ^ dir) ^ " " ^ OS.FileSys.fullPath "/usr/./bin/../lib" ^ " " ^ OS.FileSys.fullPath "/");
    val _ = line "fullPath missing" (fn () => OS.FileSys.fullPath "/none/x");
    val _ = line "realPath" (fn () => OS.FileSys.realPath dir ^ " " ^ OS.FileSys.realPath (dir ^ "/./f1"));
    val _ = line "chDir" (fn () => let val d = OS.FileSys.getDir (); val _ = OS.FileSys.chDir dir; val s = OS.FileSys.getDir (); val a = entries "."; val _ = OS.FileSys.chDir d in bool (s = d ^ "/" ^ dir) ^ a end);
    val _ = line "chDir missing" (fn () => (OS.FileSys.chDir (path "none"); "done"));
    val _ = line "setTime" (fn () => (OS.FileSys.setTime (path "y", SOME (Time.fromSeconds 1000000000)); Time.toString (OS.FileSys.modTime (path "y"))));
    val _ = line "modTime missing" (fn () => Time.toString (OS.FileSys.modTime (path "none")));
    val _ = line "fileSize missing" (fn () => Int.toString (OS.FileSys.fileSize (path "none")));
    val _ = line "isLink" (fn () => bool (OS.FileSys.isLink (path "y")));
    val _ = line "readLink" (fn () => OS.FileSys.readLink (path "y"));
    val _ = line "getEnv" (fn () => (case OS.Process.getEnv "NO_SUCH_VARIABLE" of SOME s => s | NONE => "none"));
    val _ = line "File.read" (fn () => String.toString (File.read (Path.explode (path "lines"))) ^ " " ^ commas (map String.toString (File.read_lines (Path.explode (path "lines")))));
    val _ = line "File.write_list" (fn () => (File.write_list (Path.explode (path "w")) ["a", "b", "\n"]; File.append (Path.explode (path "w")) "c"; String.toString (get "w")));
    val _ = line "File.read missing" (fn () => File.read (Path.explode (path "none")));
    val _ = line "File.exists" (fn () => bool (File.exists (Path.explode (path "w"))) ^ bool (File.exists (Path.explode (path "none"))) ^ bool (File.is_dir (Path.explode dir)) ^ bool (File.is_file (Path.explode dir)));
    val _ = line "Bytes" (fn () => let val b = Bytes.read (Path.explode (path "f200000")) in string_of_int (Bytes.size b) ^ " " ^ SHA1.rep (SHA1.digest (Bytes.content b)) end);
    val _ = line "remove" (fn () => (remove dir; bool (OS.FileSys.access (dir, []))));
  in () end;


(* paths *)

fun paths () =
  let
    val names = ["", "/", "a", "/a", "a/b", "a/b/", "//a//b", ".", "..", "../a", "a/../b", "/..", "a.b", "a.b.c", ".b", "a.", "a/b.c/d", "/a/./b/../c", "a b/c\n", "~/x"];
    fun one name f s = line (name ^ " " ^ String.toString s) (fn () => f s);
    fun opt NONE = "none" | opt (SOME s) = "+" ^ s;
    val _ = names |> List.app (fn s =>
     (one "dir" OS.Path.dir s; one "file" OS.Path.file s; one "base" OS.Path.base s; one "ext" (opt o OS.Path.ext) s; one "isAbsolute" (bool o OS.Path.isAbsolute) s; one "isRoot" (bool o OS.Path.isRoot) s;
      one "isCanonical" (bool o OS.Path.isCanonical) s; one "mkCanonical" OS.Path.mkCanonical s; one "getParent" OS.Path.getParent s; one "fromString" (fn s => let val {isAbs, vol, arcs} = OS.Path.fromString s in bool isAbs ^ vol ^ "[" ^ commas arcs ^ "]" end) s;
      one "joinBaseExt" (fn s => OS.Path.joinBaseExt {base = s, ext = SOME "x"}) s; one "Path.explode" (fn s => Path.implode (Path.explode s)) s; one "Path.expand" (fn s => Path.implode (Path.expand (Path.explode s))) s));
    val _ = names |> List.app (fn a => ["", "b", "/b", "../b", "./b"] |> List.app (fn b =>
     (line ("concat " ^ String.toString a ^ " " ^ b) (fn () => OS.Path.concat (a, b)); line ("mkRelative " ^ String.toString a ^ " " ^ b) (fn () => OS.Path.mkRelative {path = a, relativeTo = b}); line ("mkAbsolute " ^ String.toString a ^ " " ^ b) (fn () => OS.Path.mkAbsolute {path = a, relativeTo = b});
      line ("Path.append " ^ String.toString a ^ " " ^ b) (fn () => Path.implode (Path.append (Path.explode a) (Path.explode b))))));
  in () end;


(* texts of exceptions *)

exception E0; exception E1 of int; exception E2 of string * int list; exception E3 of {a: real, b: char option};
fun names () =
  (map (Posix.Error.fromWord o SysWord.fromInt) (0 upto 140) |> List.app (fn e => line "error" (fn () => OS.errorName e ^ " " ^ OS.errorMsg e ^ " " ^ (case OS.syserror (OS.errorName e) of SOME f => bool (e = f) | NONE => "none")));
    ["EPERM", "EAGAIN", "EWOULDBLOCK", "ENOTSUP", "EDEADLOCK", "ENONE", "", "ERROR77", "ERROR"] |> List.app (fn s => line ("syserror " ^ s) (fn () => (case OS.syserror s of SOME e => SysWord.toString (Posix.Error.toWord e) | NONE => "none"))));

fun exceptions () =
  [E0, E1 5, E2 ("a\n", [1, 2]), E3 {a = 1.5, b = SOME #"x"}, Fail "f", ERROR "e", Match, Bind, Div, Overflow, Subscript, Size, Chr, Domain, Span, Empty, Option, OS.SysErr ("s", NONE),
    THM ("t", 1, []), TYPE ("ty", [], []), TERM ("te", []), CTERM ("c", []), ListPair.UnequalLengths, Symtab.DUP "d", Symtab.SAME, Symtab.UNDEF "u", Inttab.DUP 5, Term_Graph.CYCLES [], Graph.CYCLES [["a", "b"], ["c"]], Int_Graph.DUP 7, Vartab.DUP ("x", 1), Typtab.UNDEF (Type ("t", [])), IO.Io {name = "n", function = "f", cause = Div},
    IO.BlockingNotSupported, IO.ClosedStream, List.Empty, OS.Path.Path, OS.Path.InvalidArc, Time.Time, Timeout.TIMEOUT (Time.fromSeconds 1), General.Fail "", Same.SAME, Pattern.Pattern, Pattern.Unif, Type.TYPE_MATCH, Type.TUNIFY]
  |> List.app (fn exn => (line "exception" (fn () => General.exnName exn ^ " " ^ General.exnMessage exn); line "message" (fn () => Runtime.exn_message exn); line "messages" (fn () => commas (map (fn (_, NONE) => "none" | (_, SOME s) => s) (Runtime.exn_messages exn)))));

fun run () =
 (ML_Print_Depth.set_print_depth 20; times 600 mathematics; files (); paths (); names (); exceptions (); OS.Process.exit OS.Process.success);

end;
