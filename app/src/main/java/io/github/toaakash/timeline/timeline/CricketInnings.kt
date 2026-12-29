package io.github.toaakash.timeline.timeline

/**
 * Scores of 50 or more, one a line: date, format, score (* for not out), opponent and city. A Test has the
 * date it began. Sources: Cricsheet (cricsheet.org) for T20 internationals and the IPL, Wikipedia for the
 * hundreds in Tests and ODIs.
 */
internal object CricketInnings {
    val KOHLI = """
        2009-04-22|IPL|50|Deccan Chargers|Cape Town
        2009-12-24|ODI|107|Sri Lanka|Kolkata
        2010-01-11|ODI|102*|Bangladesh|Mirpur
        2010-04-08|IPL|58|Deccan Chargers|Bengaluru
        2010-10-20|ODI|118|Australia|Visakhapatnam
        2010-11-28|ODI|105|New Zealand|Guwahati
        2011-02-19|ODI|100*|Bangladesh|Mirpur
        2011-04-14|IPL|71|Deccan Chargers|Hyderabad
        2011-04-26|IPL|56|Delhi Daredevils|Delhi
        2011-04-29|IPL|67|Pune Warriors|Bengaluru
        2011-05-24|IPL|70*|Chennai Super Kings|Mumbai
        2011-09-16|ODI|107|England|Cardiff
        2011-10-17|ODI|112*|England|Delhi
        2011-12-02|ODI|117|West Indies|Visakhapatnam
        2012-01-24|Test|116|Australia|Adelaide
        2012-02-28|ODI|133*|Sri Lanka|Hobart
        2012-03-13|ODI|108|Sri Lanka|Mirpur
        2012-03-18|ODI|183|Pakistan|Mirpur
        2012-04-12|IPL|57|Chennai Super Kings|Chennai
        2012-05-17|IPL|73*|Delhi Daredevils|Delhi
        2012-07-21|ODI|106|Sri Lanka|Hambantota
        2012-07-31|ODI|128*|Sri Lanka|Colombo
        2012-08-07|T20I|68|Sri Lanka|Kandy
        2012-08-31|Test|103|New Zealand|Bengaluru
        2012-09-11|T20I|70|New Zealand|Chennai
        2012-09-19|T20I|50|Afghanistan|Colombo
        2012-09-30|T20I|78*|Pakistan|Colombo
        2012-12-13|Test|103|England|Nagpur
        2013-02-22|Test|107|Australia|Chennai
        2013-04-09|IPL|93*|Sunrisers Hyderabad|Bengaluru
        2013-04-13|IPL|58|Chennai Super Kings|Chennai
        2013-04-16|IPL|65|Delhi Daredevils|Bengaluru
        2013-05-10|IPL|99|Delhi Daredevils|Delhi
        2013-05-14|IPL|57|Kings XI Punjab|Bengaluru
        2013-05-18|IPL|56*|Chennai Super Kings|Bengaluru
        2013-07-05|ODI|102|West Indies|Port of Spain
        2013-07-24|ODI|115|Zimbabwe|Harare
        2013-10-16|ODI|100*|Australia|Jaipur
        2013-10-30|ODI|115*|Australia|Nagpur
        2013-12-18|Test|119|South Africa|Johannesburg
        2014-01-19|ODI|123|New Zealand|Napier
        2014-02-14|Test|105*|New Zealand|Wellington
        2014-02-26|ODI|136|Bangladesh|Fatullah
        2014-03-23|T20I|54|West Indies|Mirpur
        2014-03-28|T20I|57*|Bangladesh|Mirpur
        2014-04-04|T20I|72*|South Africa|Mirpur
        2014-04-06|T20I|77|Sri Lanka|Mirpur
        2014-05-20|IPL|67|Sunrisers Hyderabad|Hyderabad
        2014-05-24|IPL|73|Chennai Super Kings|Bengaluru
        2014-09-07|T20I|66|England|Birmingham
        2014-10-17|ODI|127|West Indies|Dharamsala
        2014-11-16|ODI|139*|Sri Lanka|Ranchi
        2014-12-09|Test|115|Australia|Adelaide
        2014-12-09|Test|141|Australia|Adelaide
        2014-12-26|Test|169|Australia|Melbourne
        2015-01-06|Test|147|Australia|Sydney
        2015-02-15|ODI|107|Pakistan|Adelaide
        2015-04-22|IPL|51|Chennai Super Kings|Bengaluru
        2015-04-24|IPL|62*|Rajasthan Royals|Ahmedabad
        2015-05-10|IPL|82*|Mumbai Indians|Mumbai
        2015-08-12|Test|103|Sri Lanka|Galle
        2015-10-22|ODI|138|South Africa|Chennai
        2016-01-17|ODI|117|Australia|Melbourne
        2016-01-20|ODI|106|Australia|Canberra
        2016-01-26|T20I|90*|Australia|Adelaide
        2016-01-29|T20I|59*|Australia|Melbourne
        2016-01-31|T20I|50|Australia|Sydney
        2016-03-01|T20I|56*|Sri Lanka|Mirpur
        2016-03-19|T20I|55*|Pakistan|Kolkata
        2016-03-27|T20I|82*|Australia|Chandigarh
        2016-03-31|T20I|89*|West Indies|Mumbai
        2016-04-12|IPL|75|Sunrisers Hyderabad|Bengaluru
        2016-04-17|IPL|79|Delhi Daredevils|Bengaluru
        2016-04-22|IPL|80|Rising Pune Supergiants|Pune
        2016-04-24|IPL|100*|Gujarat Lions|Rajkot
        2016-05-02|IPL|52|Kolkata Knight Riders|Bengaluru
        2016-05-07|IPL|108*|Rising Pune Supergiants|Bengaluru
        2016-05-14|IPL|109|Gujarat Lions|Bengaluru
        2016-05-16|IPL|75*|Kolkata Knight Riders|Kolkata
        2016-05-18|IPL|113|Kings XI Punjab|Bengaluru
        2016-05-22|IPL|54*|Delhi Daredevils|Raipur
        2016-05-29|IPL|54|Sunrisers Hyderabad|Bengaluru
        2016-07-21|Test|200|West Indies|Antigua
        2016-10-08|Test|211|New Zealand|Indore
        2016-10-23|ODI|154*|New Zealand|Mohali
        2016-11-17|Test|167|England|Visakhapatnam
        2016-12-08|Test|235|England|Mumbai
        2017-01-15|ODI|122|England|Pune
        2017-02-09|Test|204|Bangladesh|Hyderabad
        2017-04-14|IPL|62|Mumbai Indians|Bengaluru
        2017-04-18|IPL|64|Gujarat Lions|Rajkot
        2017-04-29|IPL|55|Rising Pune Supergiant|Pune
        2017-05-14|IPL|58|Delhi Daredevils|Delhi
        2017-07-06|ODI|111*|West Indies|Kingston
        2017-07-26|Test|103*|Sri Lanka|Galle
        2017-08-31|ODI|131|Sri Lanka|Colombo
        2017-09-03|ODI|110*|Sri Lanka|Colombo
        2017-09-06|T20I|82|Sri Lanka|Colombo
        2017-10-22|ODI|121|New Zealand|Mumbai
        2017-10-29|ODI|113|New Zealand|Kanpur
        2017-11-04|T20I|65|New Zealand|Rajkot
        2017-11-16|Test|104*|Sri Lanka|Kolkata
        2017-11-24|Test|213|Sri Lanka|Nagpur
        2017-12-02|Test|243|Sri Lanka|Delhi
        2018-01-13|Test|153|South Africa|Centurion
        2018-02-01|ODI|112|South Africa|Durban
        2018-02-07|ODI|160*|South Africa|Cape Town
        2018-02-16|ODI|129*|South Africa|Centurion
        2018-04-15|IPL|57|Rajasthan Royals|Bengaluru
        2018-04-17|IPL|92*|Mumbai Indians|Mumbai
        2018-04-29|IPL|68*|Kolkata Knight Riders|Bengaluru
        2018-05-12|IPL|70|Delhi Daredevils|Delhi
        2018-08-01|Test|149|England|Birmingham
        2018-08-18|Test|103|England|Nottingham
        2018-10-04|Test|139|West Indies|Rajkot
        2018-10-21|ODI|140|West Indies|Guwahati
        2018-10-24|ODI|157*|West Indies|Visakhapatnam
        2018-10-27|ODI|107|West Indies|Pune
        2018-11-25|T20I|61*|Australia|Sydney
        2018-12-14|Test|123|Australia|Perth
        2019-01-15|ODI|104|Australia|Adelaide
        2019-02-27|T20I|72*|Australia|Bengaluru
        2019-03-05|ODI|116|Australia|Nagpur
        2019-03-08|ODI|123|Australia|Ranchi
        2019-04-05|IPL|84|Kolkata Knight Riders|Bengaluru
        2019-04-13|IPL|67|Kings XI Punjab|Chandigarh
        2019-04-19|IPL|100|Kolkata Knight Riders|Kolkata
        2019-08-06|T20I|59|West Indies|Providence
        2019-08-11|ODI|120|West Indies|Port of Spain
        2019-08-14|ODI|114*|West Indies|Port of Spain
        2019-09-18|T20I|72*|South Africa|Chandigarh
        2019-10-10|Test|254*|South Africa|Pune
        2019-11-22|Test|136|Bangladesh|Kolkata
        2019-12-06|T20I|94*|West Indies|Hyderabad
        2019-12-11|T20I|70*|West Indies|Mumbai
        2020-10-03|IPL|72*|Rajasthan Royals|Abu Dhabi
        2020-10-10|IPL|90*|Chennai Super Kings|Dubai
        2020-10-25|IPL|50|Chennai Super Kings|Dubai
        2020-12-08|T20I|85|Australia|Sydney
        2021-03-14|T20I|73*|England|Ahmedabad
        2021-03-16|T20I|77*|England|Ahmedabad
        2021-03-20|T20I|80*|England|Ahmedabad
        2021-04-22|IPL|72*|Rajasthan Royals|Mumbai
        2021-09-24|IPL|53|Chennai Super Kings|Sharjah
        2021-09-26|IPL|51|Mumbai Indians|Dubai
        2021-10-24|T20I|57|Pakistan|Dubai
        2022-02-18|T20I|52|West Indies|Kolkata
        2022-04-30|IPL|58|Gujarat Titans|Mumbai
        2022-05-19|IPL|73|Gujarat Titans|Mumbai
        2022-08-31|T20I|59*|Hong Kong|Dubai
        2022-09-04|T20I|60|Pakistan|Dubai
        2022-09-08|T20I|122*|Afghanistan|Dubai
        2022-09-25|T20I|63|Australia|Hyderabad
        2022-10-23|T20I|82*|Pakistan|Melbourne
        2022-10-27|T20I|62*|Netherlands|Sydney
        2022-11-02|T20I|64*|Bangladesh|Adelaide
        2022-11-10|T20I|50|England|Adelaide
        2022-12-10|ODI|113|Bangladesh|Chattogram
        2023-01-10|ODI|113|Sri Lanka|Guwahati
        2023-01-15|ODI|166*|Sri Lanka|Thiruvananthapuram
        2023-03-09|Test|186|Australia|Ahmedabad
        2023-04-02|IPL|82*|Mumbai Indians|Bengaluru
        2023-04-10|IPL|61|Lucknow Super Giants|Bengaluru
        2023-04-15|IPL|50|Delhi Capitals|Bengaluru
        2023-04-20|IPL|59|Punjab Kings|Chandigarh
        2023-04-26|IPL|54|Kolkata Knight Riders|Bengaluru
        2023-05-06|IPL|55|Delhi Capitals|Delhi
        2023-05-18|IPL|100|Sunrisers Hyderabad|Hyderabad
        2023-05-21|IPL|101*|Gujarat Titans|Bengaluru
        2023-07-20|Test|121|West Indies|Port of Spain
        2023-09-10|ODI|122*|Pakistan|Colombo
        2023-10-19|ODI|103*|Bangladesh|Pune
        2023-11-05|ODI|101*|South Africa|Kolkata
        2023-11-15|ODI|117|New Zealand|Mumbai
        2024-03-25|IPL|77|Punjab Kings|Bengaluru
        2024-03-29|IPL|83*|Kolkata Knight Riders|Bengaluru
        2024-04-06|IPL|113*|Rajasthan Royals|Jaipur
        2024-04-25|IPL|51|Sunrisers Hyderabad|Hyderabad
        2024-04-28|IPL|70*|Gujarat Titans|Ahmedabad
        2024-05-09|IPL|92|Punjab Kings|Dharamsala
        2024-06-29|T20I|76|South Africa|Bridgetown
        2024-11-22|Test|100*|Australia|Perth
        2025-02-23|ODI|100*|Pakistan|Dubai
        2025-03-22|IPL|59*|Kolkata Knight Riders|Kolkata
        2025-04-07|IPL|67|Mumbai Indians|Mumbai
        2025-04-13|IPL|62*|Rajasthan Royals|Jaipur
        2025-04-20|IPL|73*|Punjab Kings|New Chandigarh
        2025-04-24|IPL|70|Rajasthan Royals|Bengaluru
        2025-04-27|IPL|51|Delhi Capitals|Delhi
        2025-05-03|IPL|62|Chennai Super Kings|Bengaluru
        2025-05-27|IPL|54|Lucknow Super Giants|Lucknow
        2025-11-30|ODI|135|South Africa|Ranchi
        2025-12-03|ODI|102|South Africa|Raipur
        2026-01-18|ODI|124|New Zealand|Indore
        2026-03-28|IPL|69*|Sunrisers Hyderabad|Bengaluru
        2026-04-12|IPL|50|Mumbai Indians|Mumbai
        2026-04-24|IPL|81|Gujarat Titans|Bengaluru
        2026-05-13|IPL|105*|Kolkata Knight Riders|Raipur
        2026-05-17|IPL|58|Punjab Kings|Dharamsala
        2026-05-31|IPL|75*|Gujarat Titans|Ahmedabad
        2026-09-27|ODI|139*|West Indies|Thiruvananthapuram
        2026-12-13|ODI|136|Sri Lanka|Visakhapatnam
        2026-12-19|ODI|107*|Sri Lanka|Ahmedabad
    """

    val DHONI = """
        2005-04-05|ODI|148|Pakistan|Visakhapatnam
        2005-10-31|ODI|183*|Sri Lanka|Jaipur
        2006-01-21|Test|148|Pakistan|Faisalabad
        2007-06-10|ODI|139*|Africa XI|Chennai
        2008-04-28|IPL|65|Royal Challengers Bangalore|Bengaluru
        2008-05-10|IPL|60*|Kings XI Punjab|Chennai
        2008-06-25|ODI|109*|Hong Kong|Karachi
        2009-05-04|IPL|58*|Deccan Chargers|East London
        2009-05-07|IPL|56*|Kings XI Punjab|Centurion
        2009-10-28|ODI|124|Australia|Nagpur
        2009-11-16|Test|110|Sri Lanka|Ahmedabad
        2009-12-02|Test|100*|Sri Lanka|Mumbai
        2009-12-18|ODI|107|Sri Lanka|Nagpur
        2010-01-07|ODI|101*|Bangladesh|Mirpur
        2010-02-14|Test|132*|South Africa|Kolkata
        2010-03-16|IPL|66*|Kolkata Knight Riders|Kolkata
        2010-04-18|IPL|54*|Kings XI Punjab|Dharamsala
        2011-05-12|IPL|63*|Delhi Daredevils|Chennai
        2011-05-22|IPL|70*|Royal Challengers Bangalore|Bengaluru
        2011-11-14|Test|144|West Indies|Kolkata
        2012-05-23|IPL|51*|Mumbai Indians|Bengaluru
        2012-12-30|ODI|113*|Pakistan|Chennai
        2013-02-22|Test|224|Australia|Chennai
        2013-04-06|IPL|51|Mumbai Indians|Chennai
        2013-04-25|IPL|67*|Sunrisers Hyderabad|Chennai
        2013-05-14|IPL|58*|Delhi Daredevils|Chennai
        2013-05-26|IPL|63*|Mumbai Indians|Kolkata
        2013-10-19|ODI|139*|Australia|Mohali
        2014-05-22|IPL|57*|Sunrisers Hyderabad|Ranchi
        2015-04-11|IPL|53|Sunrisers Hyderabad|Chennai
        2016-05-21|IPL|64*|Kings XI Punjab|Visakhapatnam
        2017-01-19|ODI|134|England|Cuttack
        2017-02-01|T20I|56|England|Bengaluru
        2017-04-22|IPL|61*|Sunrisers Hyderabad|Pune
        2018-02-21|T20I|52*|South Africa|Centurion
        2018-04-15|IPL|79*|Kings XI Punjab|Chandigarh
        2018-04-25|IPL|70*|Royal Challengers Bangalore|Bengaluru
        2018-04-30|IPL|51*|Delhi Daredevils|Pune
        2019-03-31|IPL|75*|Rajasthan Royals|Chennai
        2019-04-11|IPL|58|Rajasthan Royals|Jaipur
        2019-04-21|IPL|84*|Royal Challengers Bangalore|Bengaluru
        2022-03-26|IPL|50*|Kolkata Knight Riders|Mumbai
    """
}
