//+------------------------------------------------------------------+
//| SignalReceiverEA.mq5                                             |
//| Receives order commands from SignalDroid via a Python HTTP bridge.|
//| The bridge writes JSON command files into MQL5\Files\signals\     |
//| and this EA polls that folder and executes them.                  |
//+------------------------------------------------------------------+
#property copyright "SignalDroid"
#property version   "1.00"
#property strict

input string  InpSignalDir     = "signals";   // Subfolder under MQL5\Files
input bool    InpAllowTrading  = true;        // Master switch: allow placing orders
input double  InpMaxLot        = 1.00;        // Safety cap on lot size
input int     InpSlippage      = 30;          // Deviation in points
input int     InpMagic         = 20261129;    // Magic number for EA orders
input bool    InpVerbose       = true;        // Log every action

string g_dir;

//+------------------------------------------------------------------+
int OnInit()
{
   g_dir = InpSignalDir;
   if(StringLen(g_dir) == 0) g_dir = "signals";
   FolderCreate(g_dir);
   Print("SignalDroid EA started. Watching MQL5\\Files\\", g_dir);
   EventSetTimer(2); // poll every 2 seconds
   return(INIT_SUCCEEDED);
}

//+------------------------------------------------------------------+
void OnDeinit(const int reason)
{
   EventKillTimer();
}

//+------------------------------------------------------------------+
void OnTimer()
{
   string files[];
   string pattern = g_dir + "\\cmd_*.json";
   long  handle   = FileFindFirst(pattern, files[0]);
   if(handle == INVALID_HANDLE)
      return;

   int idx = 0;
   do
   {
      ArrayResize(files, idx + 1);
      files[idx] = files[0];
      idx++;
   }
   while(FileFindNext(handle, files[0]));
   FileFindClose(handle);

   for(int i = 0; i < ArraySize(files); i++)
   {
      string path = g_dir + "\\" + files[i];
      ProcessCommand(path);
      FileDelete(path);
   }
}

//+------------------------------------------------------------------+
void ProcessCommand(const string path)
{
   int fh = FileOpen(path, FILE_READ | FILE_TXT | FILE_ANSI);
   if(fh == INVALID_HANDLE)
   {
      if(InpVerbose) Print("Cannot open ", path);
      return;
   }
   string content = "";
   while(!FileIsEnding(fh))
      content += FileReadString(fh);
   FileClose(fh);

   string action  = JsonStr(content, "action");
   double lot     = JsonNum(content, "lot");
   double sl      = JsonNum(content, "sl");
   double tp      = JsonNum(content, "tp");
   string symbol  = JsonStr(content, "symbol");
   string comment = JsonStr(content, "comment");

   // Validate before placing anything.
   if(!InpAllowTrading)
   {
      Print("Trading disabled in EA. Ignoring ", action);
      return;
   }

   // Direction must be BUY or SELL, otherwise this is not a real order.
   if(action != "BUY" && action != "SELL")
   {
      Print("Ignoring command with action='", action, "' (expected BUY/SELL).");
      return;
   }

   // Normalise common symbol variants (broker suffixes)
   if(StringLen(symbol) == 0 || !SymbolSelect(symbol, true))
   {
      symbol = _Symbol; // fall back to the chart's symbol
   }

   double price = (action == "SELL") ? SymbolInfoDouble(symbol, SYMBOL_BID)
                                     : SymbolInfoDouble(symbol, SYMBOL_ASK);
   if(price <= 0.0) price = SymbolInfoDouble(symbol, SYMBOL_LAST);

   double minLot  = SymbolInfoDouble(symbol, SYMBOL_VOLUME_MIN);
   double maxLot  = SymbolInfoDouble(symbol, SYMBOL_VOLUME_MAX);
   double stepLot = SymbolInfoDouble(symbol, SYMBOL_VOLUME_STEP);
   lot = MathMax(lot, minLot);
   lot = MathMin(lot, MathMin(maxLot, InpMaxLot));
   if(stepLot > 0.0)
      lot = MathFloor(lot / stepLot) * stepLot;

   digitsNormalise(sl, symbol);
   digitsNormalise(tp, symbol);

   MqlTradeRequest req;
   MqlTradeResult  res;
   ZeroMemory(req);
   ZeroMemory(res);

   req.action       = TRADE_ACTION_DEAL;
   req.symbol       = symbol;
   req.volume       = lot;
   req.type         = (action == "SELL") ? ORDER_TYPE_SELL : ORDER_TYPE_BUY;
   req.price        = NormalizeDouble(price, (int)SymbolInfoInteger(symbol, SYMBOL_DIGITS));
   req.sl           = sl;
   req.tp           = tp;
   req.deviation    = InpSlippage;
   req.magic        = InpMagic;
   req.comment      = comment;
   req.type_filling = ORDER_FILLING_IOC;

   bool ok = OrderSend(req, res);
   if(!ok || (res.retcode != TRADE_RETCODE_DONE && res.retcode != TRADE_RETCODE_PLACED))
   {
      Print("Order failed retcode=", res.retcode, " comment=", res.comment);
   }
   else
   {
      Print("Order OK: ", action, " ", lot, " ", symbol, " @ ", req.price,
            " SL=", sl, " TP=", tp, " ticket=", res.order);
   }
}

//+------------------------------------------------------------------+
void digitsNormalise(double &price, const string symbol)
{
   if(price <= 0.0) return;
   int digits = (int)SymbolInfoInteger(symbol, SYMBOL_DIGITS);
   price = NormalizeDouble(price, digits);
}

//+------------------------------------------------------------------+
// Minimal JSON helpers (bridge emits flat objects).
string JsonStr(const string js, const string key)
{
   string token = "\"" + key + "\":";
   int p = StringFind(js, token);
   if(p < 0) return "";
   p += StringLen(token);
   // skip whitespace
   while(p < StringLen(js) && (StringGetCharacter(js, p) == ' ')) p++;
   if(StringGetCharacter(js, p) != '"') return "";
   p++;
   int q = StringFind(js, "\"", p);
   if(q < 0) return "";
   return StringSubstr(js, p, q - p);
}

double JsonNum(const string js, const string key)
{
   string token = "\"" + key + "\":";
   int p = StringFind(js, token);
   if(p < 0) return 0.0;
   p += StringLen(token);
   int end = p;
   int n = StringLen(js);
   while(end < n)
   {
      ushort c = StringGetCharacter(js, end);
      if(c == ',' || c == '}' || c == ' ' || c == '\n' || c == '\r') break;
      end++;
   }
   string num = StringSubstr(js, p, end - p);
   return StringToDouble(num);
}
//+------------------------------------------------------------------+
