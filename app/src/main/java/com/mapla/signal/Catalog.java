package com.mapla.signal;

/** Built-in instruments. Each entry is "code|name". Anything else can be found with search. */
final class Catalog {
    static final String[] GROUPS = {"Crypto", "Gold & commodities", "Forex", "India index", "India stocks", "US stocks", "World index"};
    static final String[][] ITEMS = {
        {"BTC-USD|Bitcoin", "ETH-USD|Ethereum", "BNB-USD|BNB", "SOL-USD|Solana", "XRP-USD|XRP", "DOGE-USD|Dogecoin",
         "ADA-USD|Cardano", "AVAX-USD|Avalanche", "LINK-USD|Chainlink", "LTC-USD|Litecoin"},
        {"XAUUSD|Gold spot (approx.)", "GC=F|Gold futures", "SI=F|Silver futures", "CL=F|Crude oil WTI",
         "BZ=F|Brent oil", "NG=F|Natural gas", "HG=F|Copper", "PL=F|Platinum"},
        {"EURUSD=X|EUR/USD", "GBPUSD=X|GBP/USD", "JPY=X|USD/JPY", "CHF=X|USD/CHF", "AUDUSD=X|AUD/USD",
         "CAD=X|USD/CAD", "NZDUSD=X|NZD/USD", "EURGBP=X|EUR/GBP", "EURJPY=X|EUR/JPY", "GBPJPY=X|GBP/JPY",
         "INR=X|USD/INR", "EURINR=X|EUR/INR", "GBPINR=X|GBP/INR"},
        {"^NSEI|NIFTY 50", "^NSEBANK|BANK NIFTY", "^BSESN|SENSEX"},
        {"RELIANCE.NS|Reliance", "TCS.NS|TCS", "HDFCBANK.NS|HDFC Bank", "ICICIBANK.NS|ICICI Bank", "INFY.NS|Infosys",
         "SBIN.NS|SBI", "BHARTIARTL.NS|Airtel", "ITC.NS|ITC", "LT.NS|L&T", "HINDUNILVR.NS|Hindustan Unilever",
         "AXISBANK.NS|Axis Bank", "KOTAKBANK.NS|Kotak Bank", "BAJFINANCE.NS|Bajaj Finance", "MARUTI.NS|Maruti",
         "M&M.NS|Mahindra", "SUNPHARMA.NS|Sun Pharma", "TATASTEEL.NS|Tata Steel", "WIPRO.NS|Wipro",
         "HCLTECH.NS|HCL Tech", "ADANIENT.NS|Adani Enterprises", "ADANIPORTS.NS|Adani Ports", "ONGC.NS|ONGC",
         "NTPC.NS|NTPC", "POWERGRID.NS|Power Grid", "TITAN.NS|Titan", "ASIANPAINT.NS|Asian Paints"},
        {"AAPL|Apple", "MSFT|Microsoft", "GOOGL|Google", "AMZN|Amazon", "NVDA|Nvidia", "META|Meta", "TSLA|Tesla",
         "NFLX|Netflix", "AMD|AMD", "INTC|Intel"},
        {"^GSPC|S&P 500", "^DJI|Dow Jones", "^IXIC|Nasdaq", "^FTSE|FTSE 100", "^N225|Nikkei 225", "^GDAXI|DAX", "^HSI|Hang Seng"}
    };

    static String name(String code) {
        for (String[] group : ITEMS)
            for (String item : group)
                if (item.startsWith(code + "|")) return item.substring(code.length() + 1);
        return code;
    }
}
