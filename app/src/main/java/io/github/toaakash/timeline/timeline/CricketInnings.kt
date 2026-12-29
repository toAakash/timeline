package io.github.toaakash.timeline.timeline

/**
 * Every score of 50 or more, one a line: date, format, score (* for not out), opponent and city. A Test has
 * the date it began. Kohli's run to 19 December 2026. The data comes from Cricsheet (cricsheet.org), checked
 * against the career totals, and match reports fill in the few matches it doesn't have.
 */
internal object CricketInnings {
    val KOHLI = """
        2008-08-27|ODI|54|Sri Lanka|Colombo
        2009-04-22|IPL|50|Deccan Chargers|Cape Town
        2009-09-30|ODI|79*|West Indies|Johannesburg
        2009-12-18|ODI|54|Sri Lanka|Nagpur
        2009-12-24|ODI|107|Sri Lanka|Kolkata
        2010-01-07|ODI|91|Bangladesh|Mirpur
        2010-01-10|ODI|71*|Sri Lanka|Mirpur
        2010-01-11|ODI|102*|Bangladesh|Mirpur
        2010-02-27|ODI|57|South Africa|Ahmedabad
        2010-04-08|IPL|58|Deccan Chargers|Bengaluru
        2010-05-30|ODI|82|Sri Lanka|Bulawayo
        2010-06-05|ODI|68|Sri Lanka|Harare
        2010-10-20|ODI|118|Australia|Visakhapatnam
        2010-11-28|ODI|105|New Zealand|Guwahati
        2010-12-01|ODI|64|New Zealand|Jaipur
        2010-12-04|ODI|63*|New Zealand|Vadodara
        2011-01-12|ODI|54|South Africa|Durban
        2011-01-21|ODI|87*|South Africa|Port Elizabeth
        2011-02-19|ODI|100*|Bangladesh|Mirpur
        2011-03-20|ODI|59|West Indies|Chennai
        2011-04-14|IPL|71|Deccan Chargers|Hyderabad
        2011-04-26|IPL|56|Delhi Daredevils|Delhi
        2011-04-29|IPL|67|Pune Warriors|Bengaluru
        2011-05-24|IPL|70*|Chennai Super Kings|Mumbai
        2011-06-08|ODI|81|West Indies|Port of Spain
        2011-06-16|ODI|94|West Indies|Kingston
        2011-09-03|ODI|55|England|Chester-le-Street
        2011-09-16|ODI|107|England|Cardiff
        2011-10-17|ODI|112*|England|Delhi
        2011-10-23|ODI|86*|England|Mumbai
        2011-11-22|Test|52|West Indies|Mumbai
        2011-11-22|Test|63|West Indies|Mumbai
        2011-12-02|ODI|117|West Indies|Visakhapatnam
        2011-12-11|ODI|80|West Indies|Chennai
        2012-01-13|Test|75|Australia|Perth
        2012-01-24|Test|116|Australia|Adelaide
        2012-02-08|ODI|77|Sri Lanka|Perth
        2012-02-21|ODI|66|Sri Lanka|Brisbane
        2012-02-28|ODI|133*|Sri Lanka|Hobart
        2012-03-13|ODI|108|Sri Lanka|Mirpur
        2012-03-16|ODI|66|Bangladesh|Mirpur
        2012-03-18|ODI|183|Pakistan|Mirpur
        2012-04-12|IPL|57|Chennai Super Kings|Chennai
        2012-05-17|IPL|73*|Delhi Daredevils|Delhi
        2012-07-21|ODI|106|Sri Lanka|Hambantota
        2012-07-31|ODI|128*|Sri Lanka|Colombo
        2012-08-07|T20I|68|Sri Lanka|Kandy
        2012-08-23|Test|58|New Zealand|Hyderabad
        2012-08-31|Test|103|New Zealand|Bengaluru
        2012-08-31|Test|51*|New Zealand|Bengaluru
        2012-09-11|T20I|70|New Zealand|Chennai
        2012-09-19|T20I|50|Afghanistan|Colombo
        2012-09-30|T20I|78*|Pakistan|Colombo
        2012-12-13|Test|103|England|Nagpur
        2013-01-19|ODI|77*|England|Ranchi
        2013-02-22|Test|107|Australia|Chennai
        2013-03-14|Test|67*|Australia|Mohali
        2013-04-09|IPL|93*|Sunrisers Hyderabad|Bengaluru
        2013-04-13|IPL|58|Chennai Super Kings|Chennai
        2013-04-16|IPL|65|Delhi Daredevils|Bengaluru
        2013-05-10|IPL|99|Delhi Daredevils|Delhi
        2013-05-14|IPL|57|Kings XI Punjab|Bengaluru
        2013-05-18|IPL|56*|Chennai Super Kings|Bengaluru
        2013-06-20|ODI|58*|Sri Lanka|Cardiff
        2013-07-05|ODI|102|West Indies|Port of Spain
        2013-07-24|ODI|115|Zimbabwe|Harare
        2013-07-28|ODI|68*|Zimbabwe|Harare
        2013-10-13|ODI|61|Australia|Pune
        2013-10-16|ODI|100*|Australia|Jaipur
        2013-10-19|ODI|68|Australia|Mohali
        2013-10-30|ODI|115*|Australia|Nagpur
        2013-11-14|Test|57|West Indies|Mumbai
        2013-11-21|ODI|86|West Indies|Kochi
        2013-11-24|ODI|99|West Indies|Visakhapatnam
        2013-12-18|Test|119|South Africa|Johannesburg
        2013-12-18|Test|96|South Africa|Johannesburg
        2014-01-19|ODI|123|New Zealand|Napier
        2014-01-22|ODI|78|New Zealand|Hamilton
        2014-01-31|ODI|82|New Zealand|Wellington
        2014-02-06|Test|67|New Zealand|Auckland
        2014-02-14|Test|105*|New Zealand|Wellington
        2014-02-26|ODI|136|Bangladesh|Fatullah
        2014-03-23|T20I|54|West Indies|Mirpur
        2014-03-28|T20I|57*|Bangladesh|Mirpur
        2014-04-04|T20I|72*|South Africa|Mirpur
        2014-04-06|T20I|77|Sri Lanka|Mirpur
        2014-05-20|IPL|67|Sunrisers Hyderabad|Hyderabad
        2014-05-24|IPL|73|Chennai Super Kings|Bengaluru
        2014-09-07|T20I|66|England|Birmingham
        2014-10-11|ODI|62|West Indies|Delhi
        2014-10-17|ODI|127|West Indies|Dharamsala
        2014-11-09|ODI|53|Sri Lanka|Hyderabad
        2014-11-13|ODI|66|Sri Lanka|Kolkata
        2014-11-16|ODI|139*|Sri Lanka|Ranchi
        2014-12-09|Test|115|Australia|Adelaide
        2014-12-09|Test|141|Australia|Adelaide
        2014-12-26|Test|169|Australia|Melbourne
        2014-12-26|Test|54|Australia|Melbourne
        2015-01-06|Test|147|Australia|Sydney
        2015-02-15|ODI|107|Pakistan|Adelaide
        2015-04-22|IPL|51|Chennai Super Kings|Bengaluru
        2015-04-24|IPL|62*|Rajasthan Royals|Ahmedabad
        2015-05-10|IPL|82*|Mumbai Indians|Mumbai
        2015-08-12|Test|103|Sri Lanka|Galle
        2015-08-20|Test|78|Sri Lanka|Colombo
        2015-10-18|ODI|77|South Africa|Rajkot
        2015-10-22|ODI|138|South Africa|Chennai
        2015-12-03|Test|88|South Africa|Delhi
        2016-01-12|ODI|91|Australia|Perth
        2016-01-15|ODI|59|Australia|Brisbane
        2016-01-17|ODI|117|Australia|Melbourne
        2016-01-20|ODI|106|Australia|Canberra
        2016-01-26|T20I|90*|Australia|Adelaide
        2016-01-29|T20I|59*|Australia|Melbourne
        2016-01-31|T20I|50|Australia|Sydney
        2016-03-01|T20I|56*|Sri Lanka|Mirpur
        2016-03-19|T20I|55*|Pakistan|Kolkata
        2016-03-27|T20I|82*|Australia|Mohali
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
        2016-10-16|ODI|85*|New Zealand|Dharamsala
        2016-10-23|ODI|154*|New Zealand|Mohali
        2016-10-29|ODI|65|New Zealand|Visakhapatnam
        2016-11-17|Test|167|England|Visakhapatnam
        2016-11-17|Test|81|England|Visakhapatnam
        2016-11-26|Test|62|England|Mohali
        2016-12-08|Test|235|England|Mumbai
        2017-01-15|ODI|122|England|Pune
        2017-01-22|ODI|55|England|Kolkata
        2017-02-09|Test|204|Bangladesh|Hyderabad
        2017-04-14|IPL|62|Mumbai Indians|Bengaluru
        2017-04-18|IPL|64|Gujarat Lions|Rajkot
        2017-04-29|IPL|55|Rising Pune Supergiant|Pune
        2017-05-14|IPL|58|Delhi Daredevils|Delhi
        2017-06-04|ODI|81*|Pakistan|Birmingham
        2017-06-11|ODI|76*|South Africa|London
        2017-06-15|ODI|96*|Bangladesh|Birmingham
        2017-06-25|ODI|87|West Indies|Port of Spain
        2017-07-06|ODI|111*|West Indies|Kingston
        2017-07-26|Test|103*|Sri Lanka|Galle
        2017-08-20|ODI|82*|Sri Lanka|Dambulla
        2017-08-31|ODI|131|Sri Lanka|Colombo
        2017-09-03|ODI|110*|Sri Lanka|Colombo
        2017-09-06|T20I|82|Sri Lanka|Colombo
        2017-09-21|ODI|92|Australia|Kolkata
        2017-10-22|ODI|121|New Zealand|Mumbai
        2017-10-29|ODI|113|New Zealand|Kanpur
        2017-11-04|T20I|65|New Zealand|Rajkot
        2017-11-16|Test|104*|Sri Lanka|Kolkata
        2017-11-24|Test|213|Sri Lanka|Nagpur
        2017-12-02|Test|243|Sri Lanka|Delhi
        2017-12-02|Test|50|Sri Lanka|Delhi
        2018-01-13|Test|153|South Africa|Centurion
        2018-01-24|Test|54|South Africa|Johannesburg
        2018-02-01|ODI|112|South Africa|Durban
        2018-02-07|ODI|160*|South Africa|Cape Town
        2018-02-10|ODI|75|South Africa|Johannesburg
        2018-02-16|ODI|129*|South Africa|Centurion
        2018-04-15|IPL|57|Rajasthan Royals|Bengaluru
        2018-04-17|IPL|92*|Mumbai Indians|Mumbai
        2018-04-29|IPL|68*|Kolkata Knight Riders|Bengaluru
        2018-05-12|IPL|70|Delhi Daredevils|Delhi
        2018-07-12|ODI|75|England|Nottingham
        2018-07-17|ODI|71|England|Leeds
        2018-08-01|Test|149|England|Birmingham
        2018-08-01|Test|51|England|Birmingham
        2018-08-18|Test|103|England|Nottingham
        2018-08-18|Test|97|England|Nottingham
        2018-08-30|Test|58|England|Southampton
        2018-10-04|Test|139|West Indies|Rajkot
        2018-10-21|ODI|140|West Indies|Guwahati
        2018-10-24|ODI|157*|West Indies|Visakhapatnam
        2018-10-27|ODI|107|West Indies|Pune
        2018-11-25|T20I|61*|Australia|Sydney
        2018-12-14|Test|123|Australia|Perth
        2018-12-26|Test|82|Australia|Melbourne
        2019-01-15|ODI|104|Australia|Adelaide
        2019-01-28|ODI|60|New Zealand|Mount Maunganui
        2019-02-27|T20I|72*|Australia|Bengaluru
        2019-03-05|ODI|116|Australia|Nagpur
        2019-03-08|ODI|123|Australia|Ranchi
        2019-04-05|IPL|84|Kolkata Knight Riders|Bengaluru
        2019-04-13|IPL|67|Kings XI Punjab|Mohali
        2019-04-19|IPL|100|Kolkata Knight Riders|Kolkata
        2019-06-09|ODI|82|Australia|London
        2019-06-16|ODI|77|Pakistan|Manchester
        2019-06-22|ODI|67|Afghanistan|Southampton
        2019-06-27|ODI|72|West Indies|Manchester
        2019-06-30|ODI|66|England|Birmingham
        2019-08-06|T20I|59|West Indies|Providence
        2019-08-11|ODI|120|West Indies|Port of Spain
        2019-08-14|ODI|114*|West Indies|Port of Spain
        2019-08-22|Test|51|West Indies|Antigua
        2019-08-30|Test|76|West Indies|Kingston
        2019-09-18|T20I|72*|South Africa|Mohali
        2019-10-10|Test|254*|South Africa|Pune
        2019-11-22|Test|136|Bangladesh|Kolkata
        2019-12-06|T20I|94*|West Indies|Hyderabad
        2019-12-11|T20I|70*|West Indies|Mumbai
        2019-12-22|ODI|85|West Indies|Cuttack
        2020-01-17|ODI|78|Australia|Rajkot
        2020-01-19|ODI|89|Australia|Bengaluru
        2020-02-05|ODI|51|New Zealand|Hamilton
        2020-10-03|IPL|72*|Rajasthan Royals|Abu Dhabi
        2020-10-10|IPL|90*|Chennai Super Kings|Dubai
        2020-10-25|IPL|50|Chennai Super Kings|Dubai
        2020-11-29|ODI|89|Australia|Sydney
        2020-12-02|ODI|63|Australia|Canberra
        2020-12-08|T20I|85|Australia|Sydney
        2020-12-17|Test|74|Australia|Adelaide
        2021-02-05|Test|72|England|Chennai
        2021-02-13|Test|62|England|Chennai
        2021-03-14|T20I|73*|England|Ahmedabad
        2021-03-16|T20I|77*|England|Ahmedabad
        2021-03-20|T20I|80*|England|Ahmedabad
        2021-03-23|ODI|56|England|Pune
        2021-03-26|ODI|66|England|Pune
        2021-04-22|IPL|72*|Rajasthan Royals|Mumbai
        2021-08-25|Test|55|England|Leeds
        2021-09-02|Test|50|England|London
        2021-09-24|IPL|53|Chennai Super Kings|Sharjah
        2021-09-26|IPL|51|Mumbai Indians|Dubai
        2021-10-24|T20I|57|Pakistan|Dubai
        2022-01-11|Test|79|South Africa|Cape Town
        2022-01-19|ODI|51|South Africa|Paarl
        2022-01-23|ODI|65|South Africa|Cape Town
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
        2023-03-22|ODI|54|Australia|Chennai
        2023-04-02|IPL|82*|Mumbai Indians|Bengaluru
        2023-04-10|IPL|61|Lucknow Super Giants|Bengaluru
        2023-04-15|IPL|50|Delhi Capitals|Bengaluru
        2023-04-20|IPL|59|Punjab Kings|Mohali
        2023-04-26|IPL|54|Kolkata Knight Riders|Bengaluru
        2023-05-06|IPL|55|Delhi Capitals|Delhi
        2023-05-18|IPL|100|Sunrisers Hyderabad|Hyderabad
        2023-05-21|IPL|101*|Gujarat Titans|Bengaluru
        2023-07-12|Test|76|West Indies|Roseau
        2023-07-20|Test|121|West Indies|Port of Spain
        2023-09-10|ODI|122*|Pakistan|Colombo
        2023-09-27|ODI|56|Australia|Rajkot
        2023-10-08|ODI|85|Australia|Chennai
        2023-10-11|ODI|55*|Afghanistan|Delhi
        2023-10-19|ODI|103*|Bangladesh|Pune
        2023-10-22|ODI|95|New Zealand|Dharamsala
        2023-11-02|ODI|88|Sri Lanka|Mumbai
        2023-11-05|ODI|101*|South Africa|Kolkata
        2023-11-12|ODI|51|Netherlands|Bengaluru
        2023-11-15|ODI|117|New Zealand|Mumbai
        2023-11-19|ODI|54|Australia|Ahmedabad
        2023-12-26|Test|76|South Africa|Centurion
        2024-03-25|IPL|77|Punjab Kings|Bengaluru
        2024-03-29|IPL|83*|Kolkata Knight Riders|Bengaluru
        2024-04-06|IPL|113*|Rajasthan Royals|Jaipur
        2024-04-25|IPL|51|Sunrisers Hyderabad|Hyderabad
        2024-04-28|IPL|70*|Gujarat Titans|Ahmedabad
        2024-05-09|IPL|92|Punjab Kings|Dharamsala
        2024-06-29|T20I|76|South Africa|Bridgetown
        2024-10-16|Test|70|New Zealand|Bengaluru
        2024-11-22|Test|100*|Australia|Perth
        2025-02-12|ODI|52|England|Ahmedabad
        2025-02-23|ODI|100*|Pakistan|Dubai
        2025-03-04|ODI|84|Australia|Dubai
        2025-03-22|IPL|59*|Kolkata Knight Riders|Kolkata
        2025-04-07|IPL|67|Mumbai Indians|Mumbai
        2025-04-13|IPL|62*|Rajasthan Royals|Jaipur
        2025-04-20|IPL|73*|Punjab Kings|New Chandigarh
        2025-04-24|IPL|70|Rajasthan Royals|Bengaluru
        2025-04-27|IPL|51|Delhi Capitals|Delhi
        2025-05-03|IPL|62|Chennai Super Kings|Bengaluru
        2025-05-27|IPL|54|Lucknow Super Giants|Lucknow
        2025-10-25|ODI|74*|Australia|Sydney
        2025-11-30|ODI|135|South Africa|Ranchi
        2025-12-03|ODI|102|South Africa|Raipur
        2025-12-06|ODI|65*|South Africa|Visakhapatnam
        2026-01-11|ODI|93|New Zealand|Vadodara
        2026-01-18|ODI|124|New Zealand|Indore
        2026-03-28|IPL|69*|Sunrisers Hyderabad|Bengaluru
        2026-04-12|IPL|50|Mumbai Indians|Mumbai
        2026-04-24|IPL|81|Gujarat Titans|Bengaluru
        2026-05-13|IPL|105*|Kolkata Knight Riders|Raipur
        2026-05-17|IPL|58|Punjab Kings|Dharamsala
        2026-05-31|IPL|75*|Gujarat Titans|Ahmedabad
        2026-07-16|ODI|65|England|Cardiff
        2026-07-19|ODI|74|England|London
        2026-09-27|ODI|139*|West Indies|Thiruvananthapuram
        2026-11-04|ODI|74|New Zealand|Auckland
        2026-12-13|ODI|136|Sri Lanka|Visakhapatnam
        2026-12-19|ODI|107*|Sri Lanka|Ahmedabad
    """

    val DHONI = """
        2005-04-05|ODI|148|Pakistan|Visakhapatnam
        2005-08-29|ODI|56|Zimbabwe|Harare
        2005-09-04|ODI|67*|Zimbabwe|Harare
        2005-10-31|ODI|183*|Sri Lanka|Jaipur
        2005-11-12|ODI|80|Sri Lanka|Vadodara
        2005-12-10|Test|51*|Sri Lanka|Delhi
        2006-01-21|Test|148|Pakistan|Faisalabad
        2006-02-06|ODI|68|Pakistan|Peshawar
        2006-02-13|ODI|72*|Pakistan|Lahore
        2006-02-19|ODI|77*|Pakistan|Karachi
        2006-03-18|Test|64|England|Mumbai
        2006-04-12|ODI|96|England|Jamshedpur
        2006-04-19|ODI|59|Pakistan|Abu Dhabi
        2006-06-02|Test|69|West Indies|Antigua
        2006-10-26|ODI|51|West Indies|Ahmedabad
        2006-11-26|ODI|55|South Africa|Cape Town
        2007-01-21|ODI|62*|West Indies|Nagpur
        2007-02-14|ODI|67*|Sri Lanka|Margao
        2007-05-10|ODI|91*|Bangladesh|Mirpur
        2007-05-25|Test|51*|Bangladesh|Mirpur
        2007-06-10|ODI|139*|Africa XI|Chennai
        2007-07-19|Test|76*|England|London
        2007-08-09|Test|92|England|London
        2007-09-08|ODI|50|England|London
        2007-10-02|ODI|58|Australia|Kochi
        2007-10-08|ODI|50*|Australia|Mohali
        2007-11-05|ODI|63|Pakistan|Guwahati
        2007-11-22|Test|57|Pakistan|Delhi
        2007-11-30|Test|50*|Pakistan|Kolkata
        2008-02-05|ODI|88*|Sri Lanka|Brisbane
        2008-02-19|ODI|50*|Sri Lanka|Adelaide
        2008-04-03|Test|52|South Africa|Ahmedabad
        2008-04-28|IPL|65|Royal Challengers Bangalore|Bengaluru
        2008-05-10|IPL|60*|Kings XI Punjab|Chennai
        2008-06-14|ODI|64|Pakistan|Mirpur
        2008-06-25|ODI|109*|Hong Kong|Karachi
        2008-07-02|ODI|76|Pakistan|Karachi
        2008-07-03|ODI|67|Sri Lanka|Karachi
        2008-08-24|ODI|76|Sri Lanka|Colombo
        2008-08-27|ODI|71|Sri Lanka|Colombo
        2008-10-17|Test|68*|Australia|Mohali
        2008-10-17|Test|92|Australia|Mohali
        2008-11-06|Test|55|Australia|Nagpur
        2008-11-06|Test|56|Australia|Nagpur
        2008-11-26|ODI|50|England|Cuttack
        2008-12-11|Test|53|England|Chennai
        2009-01-28|ODI|61*|Sri Lanka|Dambulla
        2009-02-05|ODI|94|Sri Lanka|Colombo
        2009-02-08|ODI|53|Sri Lanka|Colombo
        2009-03-03|ODI|84*|New Zealand|Napier
        2009-03-08|ODI|68|New Zealand|Christchurch
        2009-04-03|Test|52|New Zealand|Wellington
        2009-04-03|Test|56*|New Zealand|Wellington
        2009-05-04|IPL|58*|Deccan Chargers|East London
        2009-05-07|IPL|56*|Kings XI Punjab|Centurion
        2009-06-28|ODI|95|West Indies|Kingston
        2009-09-14|ODI|56|Sri Lanka|Colombo
        2009-10-28|ODI|124|Australia|Nagpur
        2009-10-31|ODI|71*|Australia|Delhi
        2009-11-16|Test|110|Sri Lanka|Ahmedabad
        2009-12-02|Test|100*|Sri Lanka|Mumbai
        2009-12-15|ODI|72|Sri Lanka|Rajkot
        2009-12-18|ODI|107|Sri Lanka|Nagpur
        2010-01-07|ODI|101*|Bangladesh|Mirpur
        2010-01-24|Test|89|Bangladesh|Mirpur
        2010-02-14|Test|132*|South Africa|Kolkata
        2010-02-24|ODI|68*|South Africa|Gwalior
        2010-03-16|IPL|66*|Kolkata Knight Riders|Kolkata
        2010-04-18|IPL|54*|Kings XI Punjab|Dharamsala
        2010-06-19|ODI|56|Pakistan|Dambulla
        2010-07-26|Test|76|Sri Lanka|Colombo
        2010-08-28|ODI|67|Sri Lanka|Dambulla
        2010-11-20|Test|98|New Zealand|Nagpur
        2010-12-16|Test|90|South Africa|Centurion
        2011-04-02|ODI|91*|Sri Lanka|Mumbai
        2011-05-12|IPL|63*|Delhi Daredevils|Chennai
        2011-05-22|IPL|70*|Royal Challengers Bangalore|Bengaluru
        2011-07-06|Test|74|West Indies|Roseau
        2011-08-10|Test|74*|England|Birmingham
        2011-08-10|Test|77|England|Birmingham
        2011-09-09|ODI|69|England|London
        2011-09-11|ODI|78*|England|London
        2011-09-16|ODI|50*|England|Cardiff
        2011-10-14|ODI|87*|England|Hyderabad
        2011-10-25|ODI|75*|England|Kolkata
        2011-11-14|Test|144|West Indies|Kolkata
        2012-01-03|Test|57*|Australia|Sydney
        2012-02-14|ODI|58*|Sri Lanka|Adelaide
        2012-02-19|ODI|56|Australia|Brisbane
        2012-05-23|IPL|51*|Mumbai Indians|Bengaluru
        2012-08-04|ODI|58|Sri Lanka|Kandy
        2012-08-23|Test|73|New Zealand|Hyderabad
        2012-08-31|Test|62|New Zealand|Bengaluru
        2012-12-05|Test|52|England|Kolkata
        2012-12-13|Test|99|England|Nagpur
        2012-12-30|ODI|113*|Pakistan|Chennai
        2013-01-03|ODI|54*|Pakistan|Kolkata
        2013-01-15|ODI|72|England|Kochi
        2013-02-22|Test|224|Australia|Chennai
        2013-04-06|IPL|51|Mumbai Indians|Chennai
        2013-04-25|IPL|67*|Sunrisers Hyderabad|Chennai
        2013-05-14|IPL|58*|Delhi Daredevils|Chennai
        2013-05-26|IPL|63*|Mumbai Indians|Kolkata
        2013-10-19|ODI|139*|Australia|Mohali
        2013-11-02|ODI|62|Australia|Bengaluru
        2013-11-24|ODI|51*|West Indies|Visakhapatnam
        2013-12-05|ODI|65|South Africa|Johannesburg
        2014-01-22|ODI|56|New Zealand|Hamilton
        2014-01-25|ODI|50|New Zealand|Auckland
        2014-01-28|ODI|79*|New Zealand|Hamilton
        2014-02-14|Test|68|New Zealand|Wellington
        2014-05-22|IPL|57*|Sunrisers Hyderabad|Ranchi
        2014-07-09|Test|82|England|Nottingham
        2014-07-27|Test|50|England|Southampton
        2014-08-07|Test|71|England|Manchester
        2014-08-15|Test|82|England|London
        2014-08-27|ODI|52|England|Cardiff
        2014-10-11|ODI|51*|West Indies|Delhi
        2015-03-14|ODI|85*|Zimbabwe|Auckland
        2015-03-26|ODI|65|Australia|Sydney
        2015-04-11|IPL|53|Sunrisers Hyderabad|Chennai
        2015-06-24|ODI|69|Bangladesh|Mirpur
        2015-10-14|ODI|92*|South Africa|Indore
        2016-05-21|IPL|64*|Kings XI Punjab|Visakhapatnam
        2016-10-23|ODI|80|New Zealand|Mohali
        2017-01-19|ODI|134|England|Cuttack
        2017-02-01|T20I|56|England|Bengaluru
        2017-04-22|IPL|61*|Sunrisers Hyderabad|Pune
        2017-06-08|ODI|63|Sri Lanka|London
        2017-06-30|ODI|78*|West Indies|Antigua
        2017-07-02|ODI|54|West Indies|Antigua
        2017-08-27|ODI|67*|Sri Lanka|Kandy
        2017-09-17|ODI|79|Australia|Chennai
        2017-12-10|ODI|65|Sri Lanka|Dharamsala
        2018-02-21|T20I|52*|South Africa|Centurion
        2018-04-15|IPL|79*|Kings XI Punjab|Mohali
        2018-04-25|IPL|70*|Royal Challengers Bangalore|Bengaluru
        2018-04-30|IPL|51*|Delhi Daredevils|Pune
        2019-01-12|ODI|51|Australia|Sydney
        2019-01-15|ODI|55*|Australia|Adelaide
        2019-01-18|ODI|87*|Australia|Melbourne
        2019-03-02|ODI|59*|Australia|Hyderabad
        2019-03-31|IPL|75*|Rajasthan Royals|Chennai
        2019-04-11|IPL|58|Rajasthan Royals|Jaipur
        2019-04-21|IPL|84*|Royal Challengers Bangalore|Bengaluru
        2019-06-27|ODI|56*|West Indies|Manchester
        2019-07-09|ODI|50|New Zealand|Manchester
        2022-03-26|IPL|50*|Kolkata Knight Riders|Mumbai
    """
}
