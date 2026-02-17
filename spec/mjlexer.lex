// =========================================================== import
package rs.ac.bg.etf.pp1;

import java_cup.runtime.Symbol;

%%
// =========================================================== direktive

%{


	private Symbol new_symbol(int type) {
		// type - ID tokena
		// yyline - linija na kojoj se procitao
		// yycolumn - broj kolone gde je procitan
		return new Symbol(type, yyline+1, yycolumn);
	}
	

	private Symbol new_symbol(int type, Object value) {
		
		return new Symbol(type, yyline+1, yycolumn, value);
	}

%}


%cup	// cup kompatibilan
%line	// cuvam liniju
%column	// cuvam kolonu

%xstate COMMENT

%eofval{ // kad se dodje do eof vraca EOF simbol
	return new_symbol(sym.EOF);
%eofval}

%%

// =========================================================== regex

" " 	{ }
"\b" 	{ }
"\t" 	{ }
"\r\n" 	{ }
"\f" 	{ }


"program"					{ return new_symbol(sym.PROG, yytext()); }
"new"						{ return new_symbol(sym.NEW, yytext()); }
"print" 					{ return new_symbol(sym.PRINT, yytext()); }
"read"						{ return new_symbol(sym.READ, yytext()); }
"length"					{ return new_symbol(sym.LENGTH, yytext()); }
"enum"						{ return new_symbol(sym.ENUM, yytext()); }
"const"						{ return new_symbol(sym.CONST, yytext()); }
"void"						{ return new_symbol(sym.VOID, yytext()); }
// ?
// "ord"						{ return new_symbol(sym.ORD, yytext()); }
// B
"if"						{ return new_symbol(sym.IF, yytext()); }
"else"						{ return new_symbol(sym.ELSE, yytext()); }
"for"						{ return new_symbol(sym.FOR, yytext()); }
"break"						{ return new_symbol(sym.BREAK, yytext()); }
"continue"					{ return new_symbol(sym.CONTINUE, yytext()); }
"switch"					{ return new_symbol(sym.SWITCH, yytext()); }
"case"						{ return new_symbol(sym.CASE, yytext()); }
// modifikacija
"do"						{ return new_symbol(sym.DO, yytext()); }
"while"						{ return new_symbol(sym.WHILE, yytext()); }
"foreach" 					{ return new_symbol(sym.FOREACH, yytext()); }
"default"					{ return new_symbol(sym.DEFAULT, yytext()); }
"@" 						{ return new_symbol(sym.AT, yytext()); }

"return"					{ return new_symbol(sym.RETURN, yytext()); }

"+"							{ return new_symbol(sym.PLUS, yytext()); }
"-"							{ return new_symbol(sym.MINUS, yytext()); }
"++"						{ return new_symbol(sym.INC, yytext()); }
"--"						{ return new_symbol(sym.DEC, yytext()); }

"*"							{ return new_symbol(sym.MUL, yytext()); }
"/"							{ return new_symbol(sym.DIV, yytext()); }
"%"							{ return new_symbol(sym.MOD, yytext()); }

"="							{ return new_symbol(sym.EQUAL, yytext()); }
";"							{ return new_symbol(sym.SEMICOLON, yytext()); }
":"							{ return new_symbol(sym.COLON, yytext()); }
","							{ return new_symbol(sym.COMMA, yytext()); }
"."							{ return new_symbol(sym.DOT, yytext()); }

"("							{ return new_symbol(sym.LPAREN, yytext()); }
")"							{ return new_symbol(sym.RPAREN, yytext()); }
"["							{ return new_symbol(sym.LBRACKET, yytext()); }
"]"							{ return new_symbol(sym.RBRACKET, yytext()); }
"{"							{ return new_symbol(sym.LBRACE, yytext()); }
"}"							{ return new_symbol(sym.RBRACE, yytext()); }
"?"							{ return new_symbol(sym.QUESTIONMARK, yytext()); }
// B
"=="						{ return new_symbol(sym.IS_EQUAL, yytext()); }
"!="						{ return new_symbol(sym.IS_NOT_EQUAL, yytext()); }
">"							{ return new_symbol(sym.GREATER, yytext()); }
">="						{ return new_symbol(sym.GREATER_OR_EQUAL, yytext()); }
"<"							{ return new_symbol(sym.LESS, yytext()); }
"<="						{ return new_symbol(sym.LESS_OR_EQUAL, yytext()); }
"&&"						{ return new_symbol(sym.AND, yytext()); }
"||"						{ return new_symbol(sym.OR, yytext()); }

<YYINITIAL> "//"			{ yybegin(COMMENT); }
<COMMENT> .					{ yybegin(COMMENT); }
<COMMENT> "\r\n"			{ yybegin(YYINITIAL); }



[0-9]+						{ return new_symbol(sym.NUMBER, new Integer (yytext())); }
"'"."'"						{ return new_symbol(sym.CHARACTER, new Character(yytext().charAt(1))); }
("true" | "false")			{ return new_symbol(sym.BOOL, yytext().equals("true") ? 1 : 0); } 
([a-z]|[A-Z])[a-z|A-Z|0-9|_]*	{ return new_symbol (sym.IDENT, yytext()); }


. { System.err.println("Leksicka greska ("+yytext()+") u liniji "+(yyline+1) + "u koloni " + (yycolumn + 1) + "\n"); }
